package cn.edu.bjfu.senzhi.modules.knowledge.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.audit.OperationAuditService;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class ChatService {
    private final KnowledgeMapper db;
    private final KnowledgeSupport support;
    private final OperationAuditService auditService;
    private final Map<Long,Long> lastAskAt=new ConcurrentHashMap<>();

    public ChatService(KnowledgeMapper db,KnowledgeSupport support,OperationAuditService auditService) {
        this.db=db;this.support=support;this.auditService=auditService;
    }

    public Map<String,Object> listSessions(SessionIdentity.Principal actor,Map<String,String> query) {
        int page=KnowledgeSupport.integer(query.getOrDefault("page","1"),1,1000000);
        int size=KnowledgeSupport.integer(query.getOrDefault("pageSize","20"),1,100);
        Map<String,Object> args=Map.of("user",actor.id());
        String where="user_id=#{args.user} AND deleted_at IS NULL";
        long total=db.count("chat_session",where,args);
        int valid=(int)Math.min(page,Math.max(1,(total+size-1)/size));
        List<Map<String,Object>> rows=db.select("chat_session",where,"id DESC",args,size,(valid-1)*size);
        return Map.of("items",support.output(rows),"total",total,"page",valid,"pageSize",size);
    }

    @Transactional
    public Map<String,Object> createSession(SessionIdentity.Principal actor,Map<String,Object> body) {
        String title=text(body.get("title"));
        if(title==null||title.isBlank()) throw ApiException.bad("请填写会话标题");
        if(title.length()>160) throw ApiException.bad("会话标题不能超过160字");
        long sessions=db.count("chat_session","user_id=#{args.user} AND deleted_at IS NULL",Map.of("user",actor.id()));
        if(sessions>=200) throw new ApiException(409,"会话数量已达上限，请先清理历史会话");
        Map<String,Object> values=new LinkedHashMap<>();
        values.put("user_id",actor.id());
        values.put("title",title);
        db.insert("chat_session",values);
        long id=KnowledgeSupport.id(values.get("id"));
        auditService.success(actor.id(),actor.role(),"CREATE","CHAT_SESSION",id,Map.of("title",title));
        return support.output(db.chatSession(id));
    }

    public Map<String,Object> getSession(SessionIdentity.Principal actor,long id) {
        Map<String,Object> session=owned(actor,id);
        Map<String,Object> result=support.output(session);
        result.put("messages",messages(actor,id));
        return result;
    }

    @Transactional
    public Map<String,Object> renameSession(SessionIdentity.Principal actor,long id,Map<String,Object> body) {
        owned(actor,id);
        String title=text(body.get("title"));
        if(title==null||title.isBlank()) throw ApiException.bad("请填写会话标题");
        if(title.length()>160) throw ApiException.bad("会话标题不能超过160字");
        db.update("chat_session",id,Map.of("title",title));
        auditService.success(actor.id(),actor.role(),"UPDATE","CHAT_SESSION",id,Map.of("title",title));
        return support.output(db.chatSession(id));
    }

    @Transactional
    public void deleteSession(SessionIdentity.Principal actor,long id) {
        owned(actor,id);
        db.update("chat_session",id,Map.of("deleted_at",LocalDateTime.now()));
        auditService.success(actor.id(),actor.role(),"DELETE","CHAT_SESSION",id,Map.of("reason","逻辑删除，历史保留"));
    }

    public List<Map<String,Object>> messages(SessionIdentity.Principal actor,long sessionId) {
        owned(actor,sessionId);
        List<Map<String,Object>> rows=db.chatMessages(sessionId);
        List<Long> assistantIds=rows.stream()
            .filter(row->"ASSISTANT".equals(String.valueOf(row.get("message_type"))))
            .map(row->KnowledgeSupport.id(row.get("id"))).toList();
        Map<Long,List<Map<String,Object>>> references=new HashMap<>();
        if(!assistantIds.isEmpty()) {
            for(Map<String,Object> reference:db.referencesByMessages(assistantIds)) {
                Map<String,Object> view=referenceView(actor,reference);
                if(view==null) continue;
                long messageId=KnowledgeSupport.id(reference.get("message_id"));
                references.computeIfAbsent(messageId,key->new ArrayList<>()).add(view);
            }
        }
        List<Map<String,Object>> result=new ArrayList<>();
        for(Map<String,Object> row:rows) {
            Map<String,Object> view=support.output(row);
            if("ASSISTANT".equals(String.valueOf(row.get("message_type")))) {
                view.put("references",references.getOrDefault(KnowledgeSupport.id(row.get("id")),List.of()));
            }
            result.add(view);
        }
        return result;
    }

    @Transactional
    public Map<String,Object> ask(SessionIdentity.Principal actor,long sessionId,Map<String,Object> body) {
        owned(actor,sessionId);
        String content=text(body.get("content"));
        if(content==null||content.isBlank()) throw ApiException.bad("请输入问题");
        if(content.length()>2000) throw ApiException.bad("问题内容不能超过2000字");
        long now=System.currentTimeMillis();
        Long previous=lastAskAt.put(actor.id(),now);
        if(previous!=null&&now-previous<500) throw new ApiException(429,"提问过于频繁，请稍后再试");
        if(lastAskAt.size()>10000) lastAskAt.clear();
        long messageCount=db.count("chat_message","session_id=#{args.session}",Map.of("session",sessionId));
        if(messageCount>=2000) throw new ApiException(409,"当前会话消息过多，请新建会话");

        Map<String,Object> userMessage=new LinkedHashMap<>();
        userMessage.put("session_id",sessionId);
        userMessage.put("message_type","USER");
        userMessage.put("content",content);
        db.insert("chat_message",userMessage);
        long userMessageId=KnowledgeSupport.id(userMessage.get("id"));

        String keyword=content.length()>30?content.substring(0,30):content;
        List<Map<String,Object>> matches=db.matchEntities("%"+keyword+"%");
        List<Map<String,Object>> references=new ArrayList<>();
        boolean expertQuestionSuggested=false;
        String answer;
        if(!matches.isEmpty()) {
            answer="根据平台知识库，找到 "+matches.size()+" 个相关条目。请查看下方引用，打开对应物种或知识条目了解详情，也可以继续补充问题。";
            for(Map<String,Object> entity:matches) {
                Map<String,Object> reference=new LinkedHashMap<>();
                reference.put("message_id",null);
                reference.put("entity_id",KnowledgeSupport.id(entity.get("id")));
                reference.put("note","模板问答匹配");
                references.add(reference);
            }
        } else {
            expertQuestionSuggested=true;
            answer="当前知识库暂未收录与该问题直接匹配的条目。建议尝试物种图鉴检索、换一个关键词，"
                +"或通过“专家求助”提交问题。";
        }

        Map<String,Object> assistantMessage=new LinkedHashMap<>();
        assistantMessage.put("session_id",sessionId);
        assistantMessage.put("message_type","ASSISTANT");
        assistantMessage.put("content",answer);
        assistantMessage.put("answer_mode","TEMPLATE");
        db.insert("chat_message",assistantMessage);
        long assistantMessageId=KnowledgeSupport.id(assistantMessage.get("id"));

        List<Map<String,Object>> referenceViews=new ArrayList<>();
        for(Map<String,Object> reference:references) {
            reference.put("message_id",assistantMessageId);
            db.insert("answer_reference",reference);
            Map<String,Object> view=referenceView(actor,reference);
            if(view!=null) referenceViews.add(view);
        }

        Map<String,Object> result=new LinkedHashMap<>();
        result.put("sessionId",String.valueOf(sessionId));
        result.put("userMessage",support.output(db.select("chat_message","id=#{args.id}","id",Map.of("id",userMessageId),1,0).get(0)));
        Map<String,Object> assistantView=support.output(db.select("chat_message","id=#{args.id}","id",Map.of("id",assistantMessageId),1,0).get(0));
        assistantView.put("references",referenceViews);
        result.put("assistantMessage",assistantView);
        result.put("references",referenceViews);
        result.put("expertQuestionSuggested",expertQuestionSuggested);
        auditService.success(actor.id(),actor.role(),"ASK","CHAT_SESSION",sessionId,
            Map.of("answerMode","TEMPLATE","referenceCount",referenceViews.size()));
        return result;
    }

    Map<String,Object> owned(SessionIdentity.Principal actor,long id) {
        Map<String,Object> session=db.chatSession(id);
        if(session==null) throw new ApiException(404,"会话不存在或已删除");
        if(!String.valueOf(actor.id()).equals(String.valueOf(session.get("user_id"))))
            throw new ApiException(403,"无权访问其他用户的会话");
        return session;
    }

    Map<String,Object> referenceView(SessionIdentity.Principal actor,Map<String,Object> reference) {
        long entityId=KnowledgeSupport.id(reference.get("entity_id"));
        if(db.entityVisible(entityId,actor.id(),canReview(actor))==0) return null;
        Map<String,Object> view=support.output(reference);
        Map<String,Object> entity=db.entity(entityId);
        view.put("entityName",entity==null?null:entity.get("name"));
        view.put("entityType",entity==null?null:entity.get("entity_type"));
        return view;
    }

    boolean canReview(SessionIdentity.Principal actor) {
        return actor!=null&&(actor.admin()||actor.roles().contains("EXPERT"));
    }

    static String text(Object value) {
        return value==null?null:String.valueOf(value).trim();
    }
}
