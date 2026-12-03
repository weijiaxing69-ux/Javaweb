package cn.edu.bjfu.senzhi.modules.knowledge.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.audit.OperationAuditService;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class GraphService {
    static final Set<String> ENTITY_TYPES=Set.of("SPECIES","OBSERVATION","ARTICLE","HABITAT","FOOD","OTHER");
    private final KnowledgeMapper db;
    private final KnowledgeSupport support;
    private final OperationAuditService auditService;

    public GraphService(KnowledgeMapper db,KnowledgeSupport support,OperationAuditService auditService) {
        this.db=db;this.support=support;this.auditService=auditService;
    }

    public Map<String,Object> ensureSpeciesEntity(Map<String,Object> species) {
        long speciesId=KnowledgeSupport.id(species.get("id"));
        Map<String,Object> existing=db.entityBySpecies(speciesId);
        Map<String,Object> values=new LinkedHashMap<>();
        values.put("entity_type","SPECIES");
        values.put("name",species.get("name_zh"));
        values.put("description",species.get("introduction"));
        values.put("source",species.get("source"));
        values.put("species_id",speciesId);
        if(existing==null) {
            db.insert("knowledge_entity",values);
            return db.entity(KnowledgeSupport.id(values.get("id")));
        }
        Map<String,Object> update=new LinkedHashMap<>();
        update.put("name",values.get("name"));
        update.put("description",values.get("description"));
        update.put("source",values.get("source"));
        update.put("deleted_at",null);
        db.update("knowledge_entity",KnowledgeSupport.id(existing.get("id")),update);
        return db.entity(KnowledgeSupport.id(existing.get("id")));
    }

    public Map<String,Object> ensureArticleEntity(Map<String,Object> article) {
        long articleId=KnowledgeSupport.id(article.get("id"));
        Map<String,Object> existing=db.entityByArticle(articleId);
        Map<String,Object> values=new LinkedHashMap<>();
        values.put("entity_type","ARTICLE");
        values.put("name",article.get("title"));
        values.put("description",null);
        values.put("source",article.get("source"));
        values.put("article_id",articleId);
        if(existing==null) {
            db.insert("knowledge_entity",values);
            return db.entity(KnowledgeSupport.id(values.get("id")));
        }
        Map<String,Object> update=new LinkedHashMap<>();
        update.put("name",values.get("name"));
        update.put("source",values.get("source"));
        update.put("deleted_at",null);
        db.update("knowledge_entity",KnowledgeSupport.id(existing.get("id")),update);
        return db.entity(KnowledgeSupport.id(existing.get("id")));
    }

    public Map<String,Object> listEntities(SessionIdentity.Principal actor,String type,String keyword,Map<String,String> query) {
        if(!canReview(actor)) throw new ApiException(403,"仅专家或系统管理员可维护知识节点");
        int page=KnowledgeSupport.integer(query.getOrDefault("page","1"),1,1000000);
        int size=KnowledgeSupport.integer(query.getOrDefault("pageSize","20"),1,100);
        StringBuilder where=new StringBuilder("deleted_at IS NULL");
        Map<String,Object> args=new HashMap<>();
        if(type!=null&&!type.isBlank()) {
            if(!ENTITY_TYPES.contains(type)) throw ApiException.bad("知识节点类型无效");
            where.append(" AND entity_type=#{args.type}");args.put("type",type);
        }
        if(keyword!=null&&!keyword.isBlank()) {
            where.append(" AND (name LIKE #{args.keyword} OR description LIKE #{args.keyword})");
            args.put("keyword","%"+keyword.trim()+"%");
        }
        long total=db.count("knowledge_entity",where.toString(),args);
        int valid=(int)Math.min(page,Math.max(1,(total+size-1)/size));
        List<Map<String,Object>> rows=db.select("knowledge_entity",where.toString(),"id DESC",args,size,(valid-1)*size);
        for(Map<String,Object> row:rows) {
            Object articleId=row.get("article_id");
            if(articleId!=null) {
                Map<String,Object> article=db.article(KnowledgeSupport.id(articleId));
                row.put("article_status",article==null?"DELETED":article.get("status"));
            }
        }
        return Map.of("items",support.output(rows),"total",total,"page",valid,"pageSize",size);
    }

    @Transactional
    public Map<String,Object> createEntity(SessionIdentity.Principal actor,Map<String,Object> body) {
        if(!canReview(actor)) throw new ApiException(403,"仅专家或系统管理员可维护知识节点");
        Map<String,Object> values=values(body);
        required(values,"entity_type name source");
        String type=String.valueOf(values.get("entity_type"));
        if(!ENTITY_TYPES.contains(type)) throw ApiException.bad("知识节点类型无效");
        long speciesId=nullableId(values.get("species_id"));
        long observationId=nullableId(values.get("observation_id"));
        long articleId=nullableId(values.get("article_id"));
        switch(type) {
            case "SPECIES" -> {
                if(speciesId<1||observationId>0||articleId>0) throw ApiException.bad("物种节点必须且只能关联物种");
                if(db.species(speciesId)==null) throw ApiException.bad("关联物种不存在");
            }
            case "OBSERVATION" -> {
                if(observationId<1||speciesId>0||articleId>0) throw ApiException.bad("观察节点必须且只能关联观察");
                if(db.observation(observationId)==null) throw ApiException.bad("关联观察不存在");
            }
            case "ARTICLE" -> {
                if(articleId<1||speciesId>0||observationId>0) throw ApiException.bad("文章节点必须且只能关联文章");
                if(db.article(articleId)==null) throw ApiException.bad("关联文章不存在");
            }
            default -> {
                if(speciesId>0||observationId>0||articleId>0) throw ApiException.bad("独立知识节点不能关联物种、观察或文章");
            }
        }
        db.insert("knowledge_entity",values);
        long id=KnowledgeSupport.id(values.get("id"));
        Map<String,Object> after=db.entity(id);
        audit(actor,id,after,"CREATE");
        return support.output(after);
    }

    @Transactional
    public Map<String,Object> updateEntity(SessionIdentity.Principal actor,long id,Map<String,Object> body) {
        if(!canReview(actor)) throw new ApiException(403,"仅专家或系统管理员可维护知识节点");
        Map<String,Object> before=db.entity(id);
        if(before==null) throw new ApiException(404,"知识节点不存在或已删除");
        Map<String,Object> values=values(body);
        values.remove("entity_type");values.remove("species_id");values.remove("observation_id");values.remove("article_id");
        if(values.containsKey("name")&&(values.get("name")==null||String.valueOf(values.get("name")).isBlank())) throw ApiException.bad("节点名称不能为空");
        if(values.containsKey("source")&&(values.get("source")==null||String.valueOf(values.get("source")).isBlank())) throw ApiException.bad("节点来源不能为空");
        if(!values.isEmpty()) db.update("knowledge_entity",id,values);
        Map<String,Object> after=db.entity(id);
        audit(actor,id,after,"UPDATE");
        return support.output(after);
    }

    @Transactional
    public void deleteEntity(SessionIdentity.Principal actor,long id) {
        if(!canReview(actor)) throw new ApiException(403,"仅专家或系统管理员可维护知识节点");
        Map<String,Object> before=db.entity(id);
        if(before==null) throw new ApiException(404,"知识节点不存在或已删除");
        if(before.get("species_id")!=null||before.get("observation_id")!=null||before.get("article_id")!=null)
            throw new ApiException(409,"映射知识节点由物种、观察或文章档案维护，不能单独删除");
        if(db.relationCountForEntity(id)>0) throw new ApiException(409,"知识节点存在关系，不能删除");
        db.update("knowledge_entity",id,Map.of("deleted_at",LocalDateTime.now()));
        auditService.success(actor.id(),actor.role(),"DELETE","KNOWLEDGE_ENTITY",id,Map.of("reason","逻辑删除，历史保留"));
    }

    public Map<String,Object> graph(SessionIdentity.Principal actor,long speciesId) {
        Map<String,Object> species=db.species(speciesId);
        if(species==null) throw new ApiException(404,"物种不存在或已删除");
        boolean approved="APPROVED".equals(String.valueOf(species.get("review_status")));
        boolean privileged=canReview(actor)||(actor!=null&&String.valueOf(actor.id()).equals(String.valueOf(species.get("maintainer_id"))));
        if(!approved&&!privileged) throw new ApiException(404,"物种尚未公开");
        Map<String,Object> entity=ensureSpeciesEntity(species);
        long entityId=KnowledgeSupport.id(entity.get("id"));
        List<Map<String,Object>> relationRows=db.relationsForEntity(entityId);
        if(!canReview(actor)) relationRows=relationRows.stream()
            .filter(row->"APPROVED".equals(String.valueOf(row.get("review_status")))).toList();
        Set<Long> nodeIds=new LinkedHashSet<>();
        nodeIds.add(entityId);
        for(Map<String,Object> row:relationRows) {
            nodeIds.add(KnowledgeSupport.id(row.get("subject_id")));
            nodeIds.add(KnowledgeSupport.id(row.get("object_id")));
        }
        Map<Long,Map<String,Object>> nodesById=new LinkedHashMap<>();
        for(Map<String,Object> row:db.entitiesByIds(new ArrayList<>(nodeIds))) {
            long nodeId=KnowledgeSupport.id(row.get("id"));
            if(nodeId==entityId||canReview(actor)||db.entityVisible(nodeId,actor.id(),false)>0) {
                nodesById.put(nodeId,support.output(row));
            }
        }
        List<Map<String,Object>> nodes=new ArrayList<>(nodesById.values());
        List<Map<String,Object>> edges=new ArrayList<>();
        for(Map<String,Object> row:relationRows) {
            if(nodesById.containsKey(KnowledgeSupport.id(row.get("subject_id")))
                &&nodesById.containsKey(KnowledgeSupport.id(row.get("object_id")))) {
                edges.add(support.output(row));
            }
        }
        return Map.of("species",support.output(species),"entityId",String.valueOf(entityId),"nodes",nodes,"edges",edges);
    }

    Map<String,Object> values(Map<String,Object> body) {
        Map<String,Object> values=new LinkedHashMap<>();
        Set<String> allowed=Set.of("entity_type","name","description","source","species_id","observation_id","article_id");
        for(Map.Entry<String,Object> entry:body.entrySet()) {
            String key=KnowledgeSupport.snake(entry.getKey());
            if(!allowed.contains(key)) throw ApiException.bad("不允许修改字段："+entry.getKey());
            Object value=entry.getValue();
            if(value instanceof String text) {
                value=text.trim();
                if(text.length()>20000) throw ApiException.bad("字段过长："+entry.getKey());
                if(text.isBlank()) value=null;
            }
            if(key.endsWith("_id")&&value!=null) value=KnowledgeSupport.id(value);
            values.put(key,value);
        }
        return values;
    }

    long nullableId(Object value) {
        return value==null?0:KnowledgeSupport.id(value);
    }

    void required(Map<String,Object> row,String fields) {
        for(String key:fields.split(" ")) {
            if(row.get(key)==null||String.valueOf(row.get(key)).isBlank()) throw ApiException.bad("缺少必填字段："+KnowledgeSupport.camel(key));
        }
    }

    void audit(SessionIdentity.Principal actor,long id,Map<String,Object> after,String action) {
        auditService.success(actor.id(),actor.role(),action,"KNOWLEDGE_ENTITY",id,Map.of("reason","知识节点维护"));
    }

    boolean canReview(SessionIdentity.Principal actor) {
        return actor!=null&&(actor.admin()||actor.roles().contains("EXPERT"));
    }
}
