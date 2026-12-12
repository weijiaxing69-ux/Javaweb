package cn.edu.bjfu.senzhi.modules.knowledge.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.AuditDetails;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.ExpertHandoffRequest;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.ExpertReplyRequest;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ChatMessage;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ChatSession;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertMessage;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertQuestion;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ExpertQuestionRow;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.ExpertQuestionMapper;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import cn.edu.bjfu.senzhi.modules.knowledge.view.ExpertMessageView;
import cn.edu.bjfu.senzhi.modules.knowledge.view.ExpertQuestionView;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 问答转专家求助。
 *
 * <p>知识库未命中时，用户可把某一轮智能回答转成专家问题，写入平台共享的
 * expert_question / expert_message 表；专家或管理员受理并答复后，答复会
 * 回写到原问答会话，形成“智能问答 -> 专家兜底 -> 会话可见”的闭环。</p>
 */
@Service
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class ExpertQuestionService {
    private static final Set<String> STATUSES=Set.of(
        "UNASSIGNED","PENDING_ACCEPT","PROCESSING","WAITING_SUPPLEMENT","ANSWERED","CLOSED");

    private final KnowledgeMapper db;
    private final ExpertQuestionMapper experts;
    private final KnowledgeAudit audit;
    /** 进程内转接频率限制：同一用户 1 秒内最多提交一次，避免刷专家队列。 */
    private final Map<Long,Long> lastHandoffAt=new ConcurrentHashMap<>();

    public ExpertQuestionService(KnowledgeMapper db,ExpertQuestionMapper experts,KnowledgeAudit audit) {
        this.db=db;this.experts=experts;this.audit=audit;
    }

    /**
     * 把当前会话中的一条智能回答转成专家问题。
     * 同一回答重复提交时返回已有问题，避免用户连点产生重复工单。
     */
    @Transactional
    public ExpertQuestionView createHandoff(SessionIdentity.Principal actor,long sessionId,
                                            ExpertHandoffRequest request) {
        if(request==null||request.messageId()==null||request.messageId()<=0)
            throw ApiException.bad("请选择要转专家的智能回答");
        ChatSession session=db.findChatSessionById(sessionId);
        if(session==null) throw new ApiException(404,"会话不存在或已删除");
        if(!Objects.equals(actor.id(),session.getUserId()))
            throw new ApiException(403,"只能为自己的会话提交专家求助");
        ChatMessage assistant=db.findChatMessageById(request.messageId());
        if(assistant==null||!Objects.equals(assistant.getSessionId(),sessionId)
            ||!"ASSISTANT".equals(assistant.getMessageType()))
            throw ApiException.bad("只能针对当前会话的智能回答提交专家求助");
        if("EXPERT".equals(assistant.getAnswerMode()))
            throw ApiException.bad("专家答复不能再次转专家");

        ExpertQuestion existing=experts.findQuestionBySourceMessage(assistant.getId());
        if(existing!=null) return detailInternal(existing.getId());
        if(!db.findReferencesByMessages(List.of(assistant.getId())).isEmpty())
            throw ApiException.bad("该回答已命中知识库，无需转专家");
        long now=System.currentTimeMillis();
        Long previous=lastHandoffAt.put(actor.id(),now);
        if(previous!=null&&now-previous<1000) throw new ApiException(429,"转专家过于频繁，请稍后再试");
        if(lastHandoffAt.size()>10000) lastHandoffAt.clear();

        ChatMessage question=db.findPreviousUserMessage(sessionId,assistant.getId());
        String questionText=question==null?session.getTitle():question.getContent();
        ExpertQuestion values=new ExpertQuestion();
        values.setAskerId(actor.id());
        values.setTitle(truncate(questionText,200));
        values.setBackground(truncate("用户问题："+questionText+"\n智能回答："+assistant.getContent(),20000));
        values.setStatus("UNASSIGNED");
        values.setIsPublic(false);
        values.setSourceMessageId(assistant.getId());
        try {
            experts.insertQuestion(values);
        } catch(DuplicateKeyException ex) {
            ExpertQuestion concurrent=experts.findQuestionBySourceMessage(assistant.getId());
            if(concurrent!=null) return detailInternal(concurrent.getId());
            throw ex;
        }
        audit.success(actor,"CREATE","EXPERT_QUESTION",values.getId(),
            new AuditDetails.Reason(values.getTitle()));
        return detailInternal(values.getId());
    }

    /** 专家问题列表，仅专家/管理员可见。 */
    public PageResult<ExpertQuestionView> list(SessionIdentity.Principal actor,String status,int page,int pageSize) {
        if(!actor.admin()&&!actor.reviewer()) throw new ApiException(403,"仅专家或系统管理员可查看专家问题");
        String normalized=KnowledgeSupport.normalize(status);
        if(normalized!=null&&!STATUSES.contains(normalized)) throw ApiException.bad("专家问题状态无效");
        KnowledgeSupport.PageWindow window=KnowledgeSupport.page(page,pageSize);
        Long expertId=actor.admin()?null:experts.findExpertProfileId(actor.id());
        if(!actor.admin()&&expertId==null) throw new ApiException(403,"专家档案未启用");
        long total=experts.countQuestions(normalized,expertId);
        int valid=KnowledgeSupport.validPage(total,window);
        List<ExpertQuestionRow> rows=experts.findQuestions(normalized,expertId,window.pageSize(),
            (valid-1)*window.pageSize());
        return PageResult.of(rows.stream().map(row->ExpertQuestionView.from(row,List.of())).toList(),
            total,valid,window.pageSize());
    }

    /** 提问人可查看自己的问题，专家/管理员可查看全部。 */
    public ExpertQuestionView detail(SessionIdentity.Principal actor,long id) {
        ExpertQuestion question=experts.findQuestionById(id);
        if(question==null) throw new ApiException(404,"专家问题不存在或已删除");
        Long expertId=actor.reviewer()?experts.findExpertProfileId(actor.id()):null;
        if(!actor.admin()&&!Objects.equals(actor.id(),question.getAskerId())&&!(expertId!=null&&expertId.equals(question.getAssignedExpertId())))
            throw new ApiException(403,"只能查看自己的专家问题");
        return detailInternal(id);
    }

    /** 专家受理问题：分配给当前专家并把状态改为处理中。 */
    @Transactional
    public ExpertQuestionView accept(SessionIdentity.Principal actor,long id) {
        if(!actor.reviewer()) throw new ApiException(403,"仅专家或系统管理员可受理专家问题");
        ExpertQuestion question=experts.lockQuestionById(id);
        if(question==null) throw new ApiException(404,"专家问题不存在或已删除");
        if(!Set.of("UNASSIGNED","PENDING_ACCEPT").contains(question.getStatus()))
            throw new ApiException(409,"该问题已被受理或已结束");
        Long expertId=experts.findExpertProfileId(actor.id());
        if(expertId==null)
            throw new ApiException(403,"只有已启用专家档案的账号可以受理；管理员需另具专家角色且获分派后处理");
        if(expertId==null||!Objects.equals(question.getAssignedExpertId(),expertId))
            throw new ApiException(403,"该问题已由其他专家受理");
        if(experts.assignQuestion(id,expertId,"PROCESSING")==0)
            throw new ApiException(409,"该问题已被其他专家受理");
        audit.success(actor,"UPDATE","EXPERT_QUESTION",id,new AuditDetails.Reason("受理专家问题"));
        return detailInternal(id);
    }

    /**
     * 专家答复：写入 expert_message，状态改为 ANSWERED，并把答复追加到原会话，
     * 让提问人回到知道问答时能直接看到专家回复。
     */
    @Transactional
    public ExpertQuestionView reply(SessionIdentity.Principal actor,long id,ExpertReplyRequest request) {
        if(!actor.reviewer()) throw new ApiException(403,"仅专家或系统管理员可答复专家问题");
        String content=KnowledgeSupport.limited(
            KnowledgeSupport.required(request==null?null:request.content(),"答复"),"答复",20000);
        ExpertQuestion question=experts.lockQuestionById(id);
        if(question==null) throw new ApiException(404,"专家问题不存在或已删除");
        String status=question.getStatus();
        if("CLOSED".equals(status)||"ANSWERED".equals(status))
            throw new ApiException(409,"该问题已结束，不能重复答复");
        if(!Set.of("PROCESSING","WAITING_SUPPLEMENT").contains(status))
            throw new ApiException(409,"请先受理该问题再答复");
        Long expertId=experts.findExpertProfileId(actor.id());
        if(expertId==null)
            throw new ApiException(403,"专家档案未启用或已撤销");
        if(expertId==null||!Objects.equals(question.getAssignedExpertId(),expertId))
            throw new ApiException(403,"该问题已由其他专家受理");
        if(question.getAssignedExpertId()==null&&expertId!=null
            &&experts.assignQuestion(id,expertId,"PROCESSING")==0)
            throw new ApiException(409,"该问题已被其他专家受理");

        ExpertMessage message=new ExpertMessage();
        message.setQuestionId(id);
        message.setAuthorId(actor.id());
        message.setMessageType("REPLY");
        message.setContent(content);
        experts.insertMessage(message);
        experts.updateQuestionStatus(id,"ANSWERED");
        appendToChat(question,content);
        audit.success(actor,"UPDATE","EXPERT_QUESTION",id,new AuditDetails.Reason("答复专家问题"));
        return detailInternal(id);
    }

    private void appendToChat(ExpertQuestion question,String content) {
        if(question.getSourceMessageId()==null) return;
        ChatMessage source=db.findChatMessageById(question.getSourceMessageId());
        if(source==null) return;
        if(db.findChatSessionById(source.getSessionId())==null) return;
        ChatMessage reply=new ChatMessage();
        reply.setSessionId(source.getSessionId());
        reply.setMessageType("ASSISTANT");
        reply.setContent("专家答复："+content);
        reply.setAnswerMode("EXPERT");
        db.insertChatMessage(reply);
    }

    private ExpertQuestionView detailInternal(long id) {
        ExpertQuestionRow row=experts.findQuestionRowById(id);
        if(row==null) throw new ApiException(404,"专家问题不存在或已删除");
        List<ExpertMessageView> messages=experts.findMessages(id).stream()
            .map(ExpertMessageView::from).toList();
        return ExpertQuestionView.from(row,messages);
    }

    private static String truncate(String value,int max) {
        String text=KnowledgeSupport.normalize(value);
        if(text==null) return "";
        return text.length()<=max?text:text.substring(0,max);
    }
}
