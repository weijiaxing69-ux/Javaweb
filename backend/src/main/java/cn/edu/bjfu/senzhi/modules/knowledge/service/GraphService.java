package cn.edu.bjfu.senzhi.modules.knowledge.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.AuditDetails;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.EntityQuery;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.EntityRequest;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.Article;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.KnowledgeEntity;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.KnowledgeRelation;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.Species;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport.PageWindow;
import cn.edu.bjfu.senzhi.modules.knowledge.view.EntityView;
import cn.edu.bjfu.senzhi.modules.knowledge.view.GraphView;
import cn.edu.bjfu.senzhi.modules.knowledge.view.RelationView;
import cn.edu.bjfu.senzhi.modules.knowledge.view.SpeciesView;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 知识节点与关系图服务。
 *
 * <p>图谱节点存放在 knowledge_entity，边存放在 knowledge_relation。
 * 物种和科普文章保存时会自动生成对应节点，关系图始终引用真实业务数据。
 * 本类只接收实体/DTO，返回 EntityView 或 GraphView，不再操作 Map。</p>
 */
@Service
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class GraphService {
    /** 允许的知识节点类型；前三类必须绑定业务对象，后三类是独立概念节点。 */
    static final Set<String> ENTITY_TYPES=Set.of("SPECIES","OBSERVATION","ARTICLE","HABITAT","FOOD","OTHER");
    private final KnowledgeMapper db;
    private final KnowledgeSupport support;
    private final KnowledgeAudit audit;

    public GraphService(KnowledgeMapper db,KnowledgeSupport support,KnowledgeAudit audit) {
        this.db=db;this.support=support;this.audit=audit;
    }

    /**
     * 保证物种拥有知识节点：存在则同步名称、简介、来源并恢复逻辑删除，
     * 不存在则插入。这样图谱不需要人工预先建节点。
     */
    public KnowledgeEntity ensureSpeciesEntity(Species species) {
        KnowledgeEntity existing=db.findEntityBySpecies(species.getId());
        KnowledgeEntity values=new KnowledgeEntity();
        values.setEntityType("SPECIES");
        values.setName(species.getNameZh());
        values.setDescription(species.getIntroduction());
        values.setSource(species.getSource());
        values.setSpeciesId(species.getId());
        if(existing==null) {
            db.insertEntity(values);
            return db.findEntityById(values.getId());
        }
        values.setId(existing.getId());
        db.restoreEntity(values);
        return db.findEntityById(existing.getId());
    }

    /** 保证科普文章拥有知识节点；文章简介没有单独字段，description 保持为空。 */
    public KnowledgeEntity ensureArticleEntity(Article article) {
        KnowledgeEntity existing=db.findEntityByArticle(article.getId());
        KnowledgeEntity values=new KnowledgeEntity();
        values.setEntityType("ARTICLE");
        values.setName(article.getTitle());
        values.setDescription(null);
        values.setSource(article.getSource());
        values.setArticleId(article.getId());
        if(existing==null) {
            db.insertEntity(values);
            return db.findEntityById(values.getId());
        }
        values.setId(existing.getId());
        db.restoreEntity(values);
        return db.findEntityById(existing.getId());
    }

    /** 分页查询知识节点，仅专家和管理员可用。 */
    public PageResult<EntityView> listEntities(SessionIdentity.Principal actor,EntityQuery query) {
        if(!canReview(actor)) throw new ApiException(403,"仅系统管理员可维护知识节点");
        PageWindow window=KnowledgeSupport.page(query.page(),query.pageSize());
        String type=optionalType(query.type());
        String keyword=KnowledgeSupport.normalize(query.keyword());
        long total=db.countEntityList(type,keyword);
        int valid=KnowledgeSupport.validPage(total,window);
        List<KnowledgeEntity> rows=db.findEntityList(type,keyword,window.pageSize(),(valid-1)*window.pageSize());
        List<EntityView> items=rows.stream().map(this::entityView).toList();
        return PageResult.of(items,total,valid,window.pageSize());
    }

    /**
     * 新建知识节点。类型决定关联字段，Service 与数据库 CHECK 双重保证
     * “类型与关联对象一致”，避免脏数据。
     */
    @Transactional
    public EntityView createEntity(SessionIdentity.Principal actor,EntityRequest request) {
        if(!canReview(actor)) throw new ApiException(403,"仅系统管理员可维护知识节点");
        String type=KnowledgeSupport.oneOf(KnowledgeSupport.normalize(request.entityType()),ENTITY_TYPES,"知识节点类型无效");
        String name=KnowledgeSupport.limited(KnowledgeSupport.required(request.name(),"节点名称"),"节点名称",180);
        String source=KnowledgeSupport.limited(KnowledgeSupport.required(request.source(),"节点来源"),"节点来源",20000);
        String description=KnowledgeSupport.limited(request.description(),"节点简介",20000);
        Long speciesId=request.speciesId();
        Long observationId=request.observationId();
        Long articleId=request.articleId();
        switch(type) {
            case "SPECIES" -> {
                exactAssociation(speciesId,observationId,articleId,"物种节点必须且只能关联物种");
                if(db.findSpeciesById(speciesId)==null) throw ApiException.bad("关联物种不存在");
            }
            case "OBSERVATION" -> {
                exactAssociation(observationId,speciesId,articleId,"观察节点必须且只能关联观察");
                if(db.countObservationById(observationId)==0) throw ApiException.bad("关联观察不存在");
            }
            case "ARTICLE" -> {
                exactAssociation(articleId,speciesId,observationId,"文章节点必须且只能关联文章");
                if(db.findArticleById(articleId)==null) throw ApiException.bad("关联文章不存在");
            }
            default -> {
                if(speciesId!=null||observationId!=null||articleId!=null)
                    throw ApiException.bad("独立知识节点不能关联物种、观察或文章");
            }
        }
        KnowledgeEntity entity=new KnowledgeEntity();
        entity.setEntityType(type);
        entity.setName(name);
        entity.setDescription(description);
        entity.setSource(source);
        entity.setSpeciesId(speciesId);
        entity.setObservationId(observationId);
        entity.setArticleId(articleId);
        db.insertEntity(entity);
        KnowledgeEntity after=db.findEntityById(entity.getId());
        audit.success(actor,"CREATE","KNOWLEDGE_ENTITY",after.getId(),
            new AuditDetails.Reason("知识节点维护"));
        return entityView(after);
    }

    /** 修改知识节点：类型和关联字段创建后不可改，只更新名称、简介和来源。 */
    @Transactional
    public EntityView updateEntity(SessionIdentity.Principal actor,long id,EntityRequest request) {
        if(!canReview(actor)) throw new ApiException(403,"仅系统管理员可维护知识节点");
        KnowledgeEntity before=db.findEntityById(id);
        if(before==null) throw new ApiException(404,"知识节点不存在或已删除");
        String name=KnowledgeSupport.limited(KnowledgeSupport.required(request.name(),"节点名称"),"节点名称",180);
        String source=KnowledgeSupport.limited(KnowledgeSupport.required(request.source(),"节点来源"),"节点来源",20000);
        String description=KnowledgeSupport.limited(request.description(),"节点简介",20000);
        KnowledgeEntity values=new KnowledgeEntity();
        values.setId(id);
        values.setName(name);
        values.setDescription(description);
        values.setSource(source);
        db.updateEntity(values);
        KnowledgeEntity after=db.findEntityById(id);
        audit.success(actor,"UPDATE","KNOWLEDGE_ENTITY",id,
            new AuditDetails.Reason("知识节点维护"));
        return entityView(after);
    }

    /**
     * 删除知识节点：逻辑删除。由物种/文章自动生成的节点不允许单独删除；
     * 仍被关系引用的节点也不允许删除。
     */
    @Transactional
    public void deleteEntity(SessionIdentity.Principal actor,long id) {
        if(!canReview(actor)) throw new ApiException(403,"仅系统管理员可维护知识节点");
        KnowledgeEntity before=db.findEntityById(id);
        if(before==null) throw new ApiException(404,"知识节点不存在或已删除");
        if(before.getSpeciesId()!=null||before.getObservationId()!=null||before.getArticleId()!=null)
            throw new ApiException(409,"映射知识节点由物种、观察或文章档案维护，不能单独删除");
        if(db.countRelationsForEntity(id)>0) throw new ApiException(409,"知识节点存在关系，不能删除");
        db.softDeleteEntity(id,LocalDateTime.now());
        audit.success(actor,"DELETE","KNOWLEDGE_ENTITY",id,
            new AuditDetails.Reason("逻辑删除，历史保留"));
    }

    /**
     * 查询某个物种的知识关系图。
     * 只保留已审核关系，并要求两端节点都对当前用户可见，避免泄露未公开内容。
     */
    public GraphView graph(SessionIdentity.Principal actor,long speciesId) {
        Species species=db.findSpeciesById(speciesId);
        if(species==null) throw new ApiException(404,"物种不存在或已删除");
        boolean approved="APPROVED".equals(species.getReviewStatus());
        boolean privileged=canReview(actor);
        if(!approved&&!privileged) throw new ApiException(404,"物种尚未公开");

        KnowledgeEntity center=db.findEntityBySpecies(species.getId());
        if(center==null||center.getDeletedAt()!=null) {
            return new GraphView(SpeciesView.list(species,support.speciesImageUrl(species),canReview(actor)),
                null,List.of(),List.of());
        }
        long entityId=center.getId();
        List<KnowledgeRelation> relations=db.findRelationsForEntity(entityId).stream()
            .filter(row->"APPROVED".equals(row.getReviewStatus()))
            .toList();
        Set<Long> nodeIds=new LinkedHashSet<>();
        nodeIds.add(entityId);
        for(KnowledgeRelation relation:relations) {
            nodeIds.add(relation.getSubjectId());
            nodeIds.add(relation.getObjectId());
        }
        Map<Long,EntityView> nodesById=new LinkedHashMap<>();
        for(KnowledgeEntity entity:db.findEntitiesByIds(new ArrayList<>(nodeIds))) {
            long nodeId=entity.getId();
            if(nodeId==entityId||db.countEntityVisible(nodeId,actor.id(),false)>0) {
                nodesById.put(nodeId,entityView(entity));
            }
        }
        List<RelationView> edges=new ArrayList<>();
        for(KnowledgeRelation relation:relations) {
            EntityView subject=nodesById.get(relation.getSubjectId());
            EntityView object=nodesById.get(relation.getObjectId());
            if(subject!=null&&object!=null) {
                edges.add(RelationView.from(relation,subject.name(),object.name()));
            }
        }
        boolean canEdit=canReview(actor);
        SpeciesView speciesView=SpeciesView.list(species,support.speciesImageUrl(species),canEdit);
        return new GraphView(speciesView,String.valueOf(entityId),
            new ArrayList<>(nodesById.values()),edges);
    }

    private EntityView entityView(KnowledgeEntity entity) {
        String articleStatus=null;
        if(entity.getArticleId()!=null) {
            Article article=db.findArticleById(entity.getArticleId());
            articleStatus=article==null?"DELETED":article.getStatus();
        }
        return EntityView.from(entity,articleStatus);
    }

    /** 检查“必须且只能”设置了一个关联 ID。 */
    private static void exactAssociation(Long required,Long firstOther,Long secondOther,String message) {
        if(required==null||required<1||firstOther!=null||secondOther!=null) throw ApiException.bad(message);
    }

    private static String optionalType(String value) {
        String type=KnowledgeSupport.normalize(value);
        return type==null?null:KnowledgeSupport.oneOf(type,ENTITY_TYPES,"知识节点类型无效");
    }

    private static boolean canReview(SessionIdentity.Principal actor) {
        return actor!=null&&actor.admin();
    }
}
