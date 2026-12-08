package cn.edu.bjfu.senzhi.modules.knowledge.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.AuditDetails;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.ChatMessageRequest;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.ChatSessionRequest;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.PageQuery;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.AnswerReference;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ChatMessage;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.ChatSession;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.KnowledgeEntity;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport.PageWindow;
import cn.edu.bjfu.senzhi.modules.knowledge.view.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 知道问答服务。
 *
 * <p>这是“可演示的模板问答”：用户提问后，用整句到知识节点中做双向模糊匹配
 * （节点名/简介包含问题，或问题包含节点名），命中则返回节点引用，未命中则
 * 建议转专家求助。它保留会话、消息、引用三段数据结构，后续可以把
 * answer_mode 从 TEMPLATE 扩展成其他实现。</p>
 *
 * <p>权限规则：会话只能由创建者访问；引用还会再经过一次节点可见性校验。</p>
 */
@Service
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class ChatService {
    private final KnowledgeMapper db;
    private final KnowledgeAudit audit;
    /** 每个用户最近一次提问时间，用于 500ms 防抖；多实例部署时应换成共享存储。 */
    private final Map<Long,Long> lastAskAt=new ConcurrentHashMap<>();

    public ChatService(KnowledgeMapper db,KnowledgeAudit audit) {
        this.db=db;this.audit=audit;
    }

    /** 分页查询当前用户的问答会话。 */
    public PageResult<ChatSessionView> listSessions(SessionIdentity.Principal actor,PageQuery query) {
        PageWindow window=KnowledgeSupport.page(query.page(),query.pageSize());
        long total=db.countChatSessions(actor.id());
        int valid=KnowledgeSupport.validPage(total,window);
        List<ChatSession> rows=db.findChatSessions(actor.id(),window.pageSize(),(valid-1)*window.pageSize());
        return PageResult.of(rows.stream().map(row->ChatSessionView.from(row,null)).toList(),
            total,valid,window.pageSize());
    }

    /**
     * 新建问答会话。标题限制 160 字，每个用户最多保留 200 个未删除会话，
     * 避免演示环境被无限写入。
     */
    @Transactional
    public ChatSessionView createSession(SessionIdentity.Principal actor,ChatSessionRequest request) {
        String title=title(request.title());
        if(db.countChatSessions(actor.id())>=200) throw new ApiException(409,"会话数量已达上限，请先清理历史会话");
        ChatSession session=new ChatSession();
        session.setUserId(actor.id());
        session.setTitle(title);
        db.insertChatSession(session);
        ChatSession after=db.findChatSessionById(session.getId());
        audit.success(actor,"CREATE","CHAT_SESSION",after.getId(),
            new AuditDetails.Reason(title));
        return ChatSessionView.from(after,null);
    }

    /** 读取会话详情，并把该会话的消息一起返回。 */
    public ChatSessionView getSession(SessionIdentity.Principal actor,long id) {
        ChatSession session=owned(actor,id);
        return ChatSessionView.from(session,messages(actor,id));
    }

    /** 重命名会话，仍然只允许会话所有者操作。 */
    @Transactional
    public ChatSessionView renameSession(SessionIdentity.Principal actor,long id,ChatSessionRequest request) {
        owned(actor,id);
        String title=title(request.title());
        db.updateChatSessionTitle(id,title);
        ChatSession after=db.findChatSessionById(id);
        audit.success(actor,"UPDATE","CHAT_SESSION",id,
            new AuditDetails.Reason(title));
        return ChatSessionView.from(after,null);
    }

    /** 逻辑删除会话；消息和引用仍保留，便于审计和恢复。 */
    @Transactional
    public void deleteSession(SessionIdentity.Principal actor,long id) {
        owned(actor,id);
        db.softDeleteChatSession(id,LocalDateTime.now());
        audit.success(actor,"DELETE","CHAT_SESSION",id,
            new AuditDetails.Reason("逻辑删除，历史保留"));
    }

    /**
     * 查询会话消息，并给每条 ASSISTANT 消息挂上引用列表。
     * 引用本身也做可见性过滤：节点后来被删除或未公开时，旧消息仍保留，
     * 但前端不会看到指向不可见节点的链接。
     */
    public List<ChatMessageView> messages(SessionIdentity.Principal actor,long sessionId) {
        owned(actor,sessionId);
        List<ChatMessage> rows=db.findChatMessages(sessionId);
        List<Long> assistantIds=rows.stream()
            .filter(row->"ASSISTANT".equals(row.getMessageType()))
            .map(ChatMessage::getId)
            .toList();
        Map<Long,List<ReferenceView>> references=new HashMap<>();
        if(!assistantIds.isEmpty()) {
            for(AnswerReference reference:db.findReferencesByMessages(assistantIds)) {
                ReferenceView view=referenceView(actor,reference);
                if(view==null) continue;
                references.computeIfAbsent(reference.getMessageId(),key->new ArrayList<>()).add(view);
            }
        }
        List<ChatMessageView> result=new ArrayList<>();
        for(ChatMessage row:rows) {
            List<ReferenceView> messageReferences="ASSISTANT".equals(row.getMessageType())
                ?references.getOrDefault(row.getId(),List.of())
                :null;
            result.add(ChatMessageView.from(row,messageReferences));
        }
        return result;
    }

    /**
     * 提问并生成回答。整个方法在一个事务中完成：
     * 写入用户消息 -> 匹配知识节点 -> 写入助手回答 -> 写入引用关系。
     * 任一步失败都会回滚，避免出现“只有问题没有回答”的半截会话。
     */
    @Transactional
    public AskView ask(SessionIdentity.Principal actor,long sessionId,ChatMessageRequest request) {
        owned(actor,sessionId);
        String content=KnowledgeSupport.limited(
            KnowledgeSupport.required(request.content(),"问题"),"问题内容",2000);
        // 同一用户 500ms 内只允许一次提问，防止连点造成重复写入。
        long now=System.currentTimeMillis();
        Long previous=lastAskAt.put(actor.id(),now);
        if(previous!=null&&now-previous<500) throw new ApiException(429,"提问过于频繁，请稍后再试");
        if(lastAskAt.size()>10000) lastAskAt.clear();
        if(db.countChatMessages(sessionId)>=2000) throw new ApiException(409,"当前会话消息过多，请新建会话");

        // 先保存用户问题，再生成回答，保证消息顺序稳定。
        ChatMessage userMessage=new ChatMessage();
        userMessage.setSessionId(sessionId);
        userMessage.setMessageType("USER");
        userMessage.setContent(content);
        db.insertChatMessage(userMessage);

        // 双向匹配：问题包含节点名（如“大熊猫吃什么”命中“大熊猫”），
        // 或节点名/简介包含问题；排序与截断由 Mapper XML 完成。
        List<KnowledgeEntity> matches=db.matchEntities(content);
        boolean expertQuestionSuggested=matches.isEmpty();
        String answer=matches.isEmpty()
            ?"当前知识库暂未收录与该问题直接匹配的条目。建议尝试物种图鉴检索、换一个关键词，"
                +"或通过“专家求助”提交问题。"
            :"根据平台知识库，找到 "+matches.size()+" 个相关条目。请查看下方引用，"
                +"打开对应物种或知识条目了解详情，也可以继续补充问题。";

        ChatMessage assistantMessage=new ChatMessage();
        assistantMessage.setSessionId(sessionId);
        assistantMessage.setMessageType("ASSISTANT");
        assistantMessage.setContent(answer);
        assistantMessage.setAnswerMode("TEMPLATE");
        db.insertChatMessage(assistantMessage);

        // 引用必须等助手消息拿到自增 ID 后再写入，才能建立 message_id 外键。
        List<ReferenceView> referenceViews=new ArrayList<>();
        for(KnowledgeEntity entity:matches) {
            AnswerReference reference=new AnswerReference();
            reference.setMessageId(assistantMessage.getId());
            reference.setEntityId(entity.getId());
            reference.setNote("模板问答匹配");
            db.insertReference(reference);
            ReferenceView view=referenceView(actor,reference);
            if(view!=null) referenceViews.add(view);
        }

        ChatMessage savedUser=db.findChatMessageById(userMessage.getId());
        ChatMessage savedAssistant=db.findChatMessageById(assistantMessage.getId());
        ChatMessageView userView=ChatMessageView.from(savedUser,null);
        ChatMessageView assistantView=ChatMessageView.from(savedAssistant,referenceViews);
        audit.success(actor,"ASK","CHAT_SESSION",sessionId,
            new AuditDetails.Ask("TEMPLATE",referenceViews.size()));
        return new AskView(String.valueOf(sessionId),userView,assistantView,referenceViews,expertQuestionSuggested);
    }

    /** 校验会话存在且属于当前用户，返回会话实体。 */
    private ChatSession owned(SessionIdentity.Principal actor,long id) {
        ChatSession session=db.findChatSessionById(id);
        if(session==null) throw new ApiException(404,"会话不存在或已删除");
        if(!Objects.equals(actor.id(),session.getUserId())) throw new ApiException(403,"无权访问其他用户的会话");
        return session;
    }

    /**
     * 把引用实体转成前端视图；返回 null 表示该节点当前不可见，
     * 调用方应跳过，避免旧回答泄露未公开节点。
     */
    private ReferenceView referenceView(SessionIdentity.Principal actor,AnswerReference reference) {
        long entityId=reference.getEntityId();
        if(db.countEntityVisible(entityId,actor.id(),canReview(actor))==0) return null;
        KnowledgeEntity entity=db.findEntityById(entityId);
        return ReferenceView.from(reference,entity==null?null:entity.getName(),
            entity==null?null:entity.getEntityType());
    }

    private static String title(String value) {
        return KnowledgeSupport.limited(KnowledgeSupport.required(value,"会话标题"),"会话标题",160);
    }

    private static boolean canReview(SessionIdentity.Principal actor) {
        return actor!=null&&actor.reviewer();
    }
}
