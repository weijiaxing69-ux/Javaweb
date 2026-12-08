package cn.edu.bjfu.senzhi.modules.knowledge.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.*;
import cn.edu.bjfu.senzhi.modules.knowledge.entity.*;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport.PageWindow;
import cn.edu.bjfu.senzhi.modules.knowledge.view.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 知识模块业务核心。
 *
 * <p>Controller 只接收强类型请求；本类负责权限、可见性、状态流转、事务和审计。
 * Mapper 直接返回实体，Service 再组装成前端需要的视图对象。
 * 整个链路不再使用 Map&lt;String,Object&gt; 传递业务数据。</p>
 */
@Service
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class KnowledgeService {
    static final Set<String> RANKS=Set.of("KINGDOM","PHYLUM","CLASS","ORDER","FAMILY","GENUS","SPECIES","OTHER");
    static final Set<String> CATEGORIES=Set.of("ANIMAL","PLANT");
    static final Set<String> REVIEW=Set.of("PENDING","APPROVED","RETURNED");
    static final Set<String> ARTICLE_STATUS=Set.of("DRAFT","PENDING","PUBLISHED","RETURNED","OFFLINE");
    static final String PENDING="PENDING";

    private final KnowledgeMapper db;
    private final KnowledgeSupport support;
    private final GraphService graph;
    private final ChatService chat;
    private final KnowledgeAudit audit;
    private final TransactionTemplate transactions;

    public KnowledgeService(KnowledgeMapper db,KnowledgeSupport support,GraphService graph,ChatService chat,
                            KnowledgeAudit audit,TransactionTemplate transactions) {
        this.db=db;this.support=support;this.graph=graph;this.chat=chat;
        this.audit=audit;this.transactions=transactions;
    }

    /** 模块 readiness：执行一次极轻量查询，确认数据库可用。 */
    public ReadinessView readiness() {
        db.taxonCount();
        return ReadinessView.up();
    }

    // ==================== 分类树 ====================

    /** 分类列表；支持父节点和关键词筛选。 */
    public PageResult<TaxonView> taxa(TaxonQuery query) {
        PageWindow window=KnowledgeSupport.page(query.page(),query.pageSize());
        String keyword=KnowledgeSupport.normalize(query.keyword());
        long total=db.countTaxa(keyword,query.parentId());
        int valid=KnowledgeSupport.validPage(total,window);
        List<Taxon> rows=db.findTaxa(keyword,query.parentId(),window.pageSize(),offset(valid,window.pageSize()));
        return PageResult.of(rows.stream().map(TaxonView::list).toList(),total,valid,window.pageSize());
    }

    /** 分类树：一次查全表后在内存组装 children，再自底向上汇总物种数。 */
    public List<TaxonView> taxonTree() {
        List<Taxon> rows=db.findAllTaxa();
        Map<Long,TaxonNode> nodes=new LinkedHashMap<>();
        for(Taxon row:rows) nodes.put(row.getId(),new TaxonNode(row,db.countSpeciesInTaxon(row.getId())));
        List<TaxonNode> roots=new ArrayList<>();
        for(TaxonNode node:nodes.values()) {
            Long parentId=node.taxon.getParentId();
            TaxonNode parent=parentId==null?null:nodes.get(parentId);
            if(parent==null) roots.add(node);
            else parent.children.add(node);
        }
        for(TaxonNode root:roots) aggregateSpecies(root);
        return roots.stream().map(this::treeView).toList();
    }

    private static final class TaxonNode {
        private final Taxon taxon;
        private final long ownSpeciesCount;
        private final List<TaxonNode> children=new ArrayList<>();
        private long totalSpeciesCount;

        private TaxonNode(Taxon taxon,long ownSpeciesCount) {
            this.taxon=taxon;
            this.ownSpeciesCount=ownSpeciesCount;
        }
    }

    private long aggregateSpecies(TaxonNode node) {
        long total=node.ownSpeciesCount;
        for(TaxonNode child:node.children) total+=aggregateSpecies(child);
        node.totalSpeciesCount=total;
        return total;
    }

    private TaxonView treeView(TaxonNode node) {
        List<TaxonView> children=node.children.stream().map(this::treeView).toList();
        return TaxonView.tree(node.taxon,node.totalSpeciesCount,children.size(),children);
    }

    public TaxonView taxon(long id) {
        Taxon taxon=db.findTaxonById(id);
        if(taxon==null) throw new ApiException(404,"分类不存在或已删除");
        return taxonDetail(taxon);
    }

    private TaxonView taxonDetail(Taxon taxon) {
        long id=taxon.getId();
        List<TaxonView> path=db.findTaxonAncestors(id).stream().map(TaxonView::summary).toList();
        return TaxonView.detail(taxon,db.countSpeciesInTaxon(id),db.countChildTaxa(id),path);
    }

    /** 分类维护：仅系统管理员；校验等级、父节点和环后插入/更新，并写审计。 */
    @Transactional
    public TaxonView saveTaxon(SessionIdentity.Principal actor,Long id,TaxonRequest request) {
        if(!admin(actor)) throw new ApiException(403,"仅系统管理员可维护分类");
        boolean create=id==null;
        Taxon before=create?null:db.lockTaxon(id);
        if(!create&&(before==null||before.getDeletedAt()!=null)) throw new ApiException(404,"分类不存在或已删除");
        Taxon values=new Taxon();
        values.setId(id);
        values.setParentId(request.parentId());
        values.setNameZh(KnowledgeSupport.limited(KnowledgeSupport.required(request.nameZh(),"中文名"),"中文名",100));
        values.setScientificName(KnowledgeSupport.limited(
            KnowledgeSupport.required(request.scientificName(),"学名"),"学名",180));
        values.setRankCode(KnowledgeSupport.oneOf(KnowledgeSupport.normalize(request.rankCode()),RANKS,"分类等级无效"));
        values.setSource(KnowledgeSupport.limited(KnowledgeSupport.required(request.source(),"来源"),"来源",20000));
        values.setSortNo(request.sortNo()==null?0:request.sortNo());
        checkTaxonParent(create?0:id,values.getParentId(),values.getRankCode());
        if(create) {
            db.insertTaxon(values);
        } else {
            db.updateTaxon(values);
        }
        Taxon after=db.findTaxonById(values.getId());
        audit.record(actor,"TAXON",values.getId(),before,after,create?"CREATE":"UPDATE","分类维护");
        return taxonDetail(after);
    }

    /**
     * 分类父节点校验：
     * 1. 不能以自身为父；2. 父节点必须存在；3. 子等级必须低于父等级；
     * 4. 从父节点向上遍历，最多 100 层，发现自身即成环。
     */
    private void checkTaxonParent(long id,Long parentId,String rank) {
        if(parentId==null) return;
        positiveId(parentId,"父分类");
        if(id>0&&parentId==id) throw ApiException.bad("分类不能以自身为父节点");
        Taxon parent=db.findTaxonById(parentId);
        if(parent==null) throw ApiException.bad("父分类不存在或已删除");
        int parentRank=rankOrder(parent.getRankCode());
        int childRank=rankOrder(rank);
        if(parentRank>0&&childRank>0&&childRank!=8&&parentRank>=childRank) throw ApiException.bad("子分类等级必须低于父分类等级");
        long cursor=parentId;
        for(int guard=0;guard<100;guard++) {
            if(id>0&&cursor==id) throw ApiException.bad("分类父子关系不能形成环");
            Taxon current=db.findTaxonById(cursor);
            if(current==null||current.getParentId()==null) return;
            cursor=current.getParentId();
        }
        throw ApiException.bad("分类层级过深或存在环");
    }

    private static int rankOrder(String rank) {
        return switch(String.valueOf(rank)) {
            case "KINGDOM" -> 1;
            case "PHYLUM" -> 2;
            case "CLASS" -> 3;
            case "ORDER" -> 4;
            case "FAMILY" -> 5;
            case "GENUS" -> 6;
            case "SPECIES" -> 7;
            case "OTHER" -> 8;
            default -> 0;
        };
    }

    // ==================== 物种图鉴 ====================

    /** 物种列表：非审核人员只看到已审核档案。 */
    public PageResult<SpeciesView> species(SessionIdentity.Principal actor,SpeciesQuery query) {
        PageWindow window=KnowledgeSupport.page(query.page(),query.pageSize());
        boolean approvedOnly=!canReview(actor);
        String reviewStatus=approvedOnly?null:optionalReview(query.reviewStatus());
        String category=optionalCategory(query.category());
        String keyword=KnowledgeSupport.normalize(query.keyword());
        long total=db.countSpeciesList(keyword,query.taxonId(),category,reviewStatus,approvedOnly);
        int valid=KnowledgeSupport.validPage(total,window);
        List<Species> rows=db.findSpeciesList(keyword,query.taxonId(),category,reviewStatus,approvedOnly,
            window.pageSize(),offset(valid,window.pageSize()));
        List<SpeciesView> items=rows.stream()
            .map(row->SpeciesView.list(row,support.speciesImageUrl(row),canEditSpecies(actor,row)))
            .toList();
        return PageResult.of(items,total,valid,window.pageSize());
    }

    /** 物种下拉选项：只返回已审核、未删除物种。 */
    public List<SpeciesView> speciesOptions() {
        return db.findSpeciesOptions().stream()
            .map(row->SpeciesView.list(row,support.speciesImageUrl(row),false))
            .toList();
    }

    /**
     * 外部名称解析约定：优先按学名精确匹配，其次按中文名精确匹配；
     * 中文名重名时返回候选而不是猜测。调用方必须使用返回的 speciesId
     * 作为外键，不能把中文名或外部名称直接写入业务表。
     */
    public SpeciesResolveView resolveSpecies(String scientificName,String nameZh) {
        String scientific=KnowledgeSupport.normalize(scientificName);
        String chinese=KnowledgeSupport.normalize(nameZh);
        if(scientific==null&&chinese==null)
            throw ApiException.bad("请提供学名或中文名");
        if(scientific!=null) {
            Species exact=db.findApprovedSpeciesByScientificName(scientific);
            if(exact!=null) return matched(exact,"SCIENTIFIC_NAME");
        }
        if(chinese!=null) {
            List<Species> matches=db.findApprovedSpeciesByNameZh(chinese);
            if(matches.size()==1) return matched(matches.get(0),"CHINESE_NAME");
            if(matches.size()>1) {
                List<SpeciesView> candidates=matches.stream().limit(10)
                    .map(row->SpeciesView.list(row,support.speciesImageUrl(row),false)).toList();
                return new SpeciesResolveView(false,null,null,null,"AMBIGUOUS",null,candidates);
            }
        }
        return new SpeciesResolveView(false,null,null,null,"NOT_FOUND",null,List.of());
    }

    private SpeciesResolveView matched(Species row,String matchType) {
        return new SpeciesResolveView(true,KnowledgeSupport.idText(row.getId()),row.getNameZh(),
            row.getScientificName(),matchType,row.getReviewStatus(),List.of());
    }

    public SpeciesView species(SessionIdentity.Principal actor,long id) {
        Species species=db.findSpeciesById(id);
        if(species==null) throw new ApiException(404,"物种不存在或已删除");
        return speciesDetail(actor,species);
    }

    /**
     * 读取本地物种图片。
     * 先校验物种可见性，未审核物种的图片不会绕过详情权限被读取。
     */
    public org.springframework.core.io.Resource speciesImage(SessionIdentity.Principal actor,long id) {
        Species species=db.findSpeciesById(id);
        if(species==null||!canSeeSpecies(actor,species)) throw new ApiException(404,"物种不存在或尚未公开");
        var image=support.speciesImageResource(species.getScientificName());
        if(image==null) throw new ApiException(404,"该物种暂无本地图片");
        return image;
    }

    /**
     * 物种详情：可见性校验 + 样本计数视图 + 分类路径 + 本地图片 + 收藏状态。
     * 视图异常时降级为 0，不影响物种详情本身。
     */
    private SpeciesView speciesDetail(SessionIdentity.Principal actor,Species row) {
        if(!canSeeSpecies(actor,row)) throw new ApiException(404,"物种不存在或尚未公开");
        long id=row.getId();
        SpeciesSampleCountView counts;
        try {
            SpeciesSampleCount sampleCounts=db.findSampleCounts(id);
            counts=sampleCounts==null?SpeciesSampleCountView.zero(id):SpeciesSampleCountView.from(sampleCounts);
        } catch(RuntimeException ex) {
            counts=SpeciesSampleCountView.zero(id);
        }
        List<TaxonView> path=row.getTaxonId()==null?null
            :db.findTaxonAncestors(row.getTaxonId()).stream().map(TaxonView::summary).toList();
        Boolean favorited=null;
        if(actor!=null) {
            Favorite favorite=db.findFavorite(actor.id(),id);
            favorited=favorite!=null&&Boolean.TRUE.equals(favorite.getIsActive());
        }
        return SpeciesView.detail(row,support.speciesImageUrl(row),canEditSpecies(actor,row),path,counts,favorited);
    }

    /**
     * 物种维护：
     * 新建仅专家/管理员；编辑仅维护人/专家/管理员。
     * 只提交 reviewStatus 时走审核专用分支；完整表单才更新档案内容。
     */
    @Transactional
    public SpeciesView saveSpecies(SessionIdentity.Principal actor,Long id,SpeciesRequest request) {
        boolean reviewer=canReview(actor);
        boolean create=id==null;
        if(create&&!reviewer) throw new ApiException(403,"仅专家或系统管理员可新建物种");
        Species before=create?null:db.lockSpecies(id);
        if(!create&&(before==null||before.getDeletedAt()!=null)) throw new ApiException(404,"物种不存在或已删除");
        if(!create&&!reviewer&&!Objects.equals(actor.id(),before.getMaintainerId()))
            throw new ApiException(403,"仅维护人、专家或管理员可编辑物种");

        if(!create&&isReviewOnly(request)) {
            if(!reviewer) throw new ApiException(403,"仅专家或系统管理员可修改审核状态");
            String status=reviewStatus(request.reviewStatus());
            db.updateSpeciesReview(id,status);
            Species after=db.findSpeciesById(id);
            graph.ensureSpeciesEntity(after);
            audit.record(actor,"SPECIES",id,before,after,"UPDATE","物种审核状态维护");
            return speciesDetail(actor,after);
        }

        String nameZh=KnowledgeSupport.limited(KnowledgeSupport.required(request.nameZh(),"中文名"),"中文名",100);
        String scientificName=KnowledgeSupport.limited(
            KnowledgeSupport.required(request.scientificName(),"学名"),"学名",180);
        String category=KnowledgeSupport.oneOf(KnowledgeSupport.normalize(request.category()),CATEGORIES,
            "物种类别必须为ANIMAL或PLANT");
        String habitat=KnowledgeSupport.limited(KnowledgeSupport.required(request.habitat(),"生境"),"生境",20000);
        String morphology=KnowledgeSupport.limited(
            KnowledgeSupport.required(request.morphology(),"形态特征"),"形态特征",20000);
        String introduction=KnowledgeSupport.limited(
            KnowledgeSupport.required(request.introduction(),"简介"),"简介",20000);
        String source=KnowledgeSupport.limited(KnowledgeSupport.required(request.source(),"来源"),"来源",20000);
        String protectionLevel=KnowledgeSupport.limited(request.protectionLevel(),"保护级别",80);
        long taxonId=positiveId(request.taxonId(),"种级分类");
        Taxon taxon=db.findTaxonById(taxonId);
        if(taxon==null||!"SPECIES".equals(taxon.getRankCode())) throw ApiException.bad("物种必须关联种级分类节点");
        long excludeId=create?0:id;
        if(db.countSpeciesByName(scientificName,excludeId)>0) throw new ApiException(409,"学名已存在（含已删除历史）");
        if(db.countSpeciesByTaxon(taxonId,excludeId)>0) throw new ApiException(409,"该分类节点已有物种档案（含已删除历史）");

        Species values=new Species();
        values.setId(id);
        values.setTaxonId(taxonId);
        values.setNameZh(nameZh);
        values.setScientificName(scientificName);
        values.setCategory(category);
        values.setHabitat(habitat);
        values.setMorphology(morphology);
        values.setIntroduction(introduction);
        values.setSource(source);
        values.setProtectionLevel(protectionLevel);
        String requestedReview=KnowledgeSupport.normalize(request.reviewStatus());
        if(create) {
            values.setMaintainerId(actor.id());
            values.setReviewStatus(requestedReview==null?PENDING:reviewStatus(requestedReview));
            db.insertSpecies(values);
        } else {
            values.setReviewStatus(reviewer
                ? (requestedReview==null?before.getReviewStatus():reviewStatus(requestedReview))
                : PENDING);
            db.updateSpecies(values);
        }
        Species after=db.findSpeciesById(values.getId());
        graph.ensureSpeciesEntity(after);
        audit.record(actor,"SPECIES",values.getId(),before,after,create?"CREATE":"UPDATE","物种档案维护");
        return speciesDetail(actor,after);
    }

    private static boolean isReviewOnly(SpeciesRequest request) {
        return request.reviewStatus()!=null
            && request.taxonId()==null
            && request.nameZh()==null
            && request.scientificName()==null
            && request.category()==null
            && request.habitat()==null
            && request.morphology()==null
            && request.introduction()==null
            && request.source()==null
            && request.protectionLevel()==null;
    }

    /** 物种可见性：已审核所有人可见；待审仅专家/管理员/维护人可见。 */
    private boolean canSeeSpecies(SessionIdentity.Principal actor,Species row) {
        if("APPROVED".equals(row.getReviewStatus())) return true;
        if(canReview(actor)) return true;
        return actor!=null&&Objects.equals(actor.id(),row.getMaintainerId());
    }

    private boolean canEditSpecies(SessionIdentity.Principal actor,Species row) {
        return canReview(actor)||(actor!=null&&Objects.equals(actor.id(),row.getMaintainerId()));
    }

    // ==================== 科普文章 ====================

    public PageResult<ArticleView> articles(SessionIdentity.Principal actor,ArticleQuery query) {
        PageWindow window=KnowledgeSupport.page(query.page(),query.pageSize());
        String status=optionalArticleStatus(query.status());
        String keyword=KnowledgeSupport.normalize(query.keyword());
        boolean mine=query.mine();
        boolean admin=admin(actor);
        long total=db.countArticleList(keyword,mine,actor.id(),admin,status);
        int valid=KnowledgeSupport.validPage(total,window);
        List<Article> rows=db.findArticleList(keyword,mine,actor.id(),admin,status,
            window.pageSize(),offset(valid,window.pageSize()));
        List<ArticleView> items=rows.stream()
            .map(row->ArticleView.from(row,canEditArticle(actor,row)))
            .toList();
        return PageResult.of(items,total,valid,window.pageSize());
    }

    public ArticleView article(SessionIdentity.Principal actor,long id) {
        Article article=db.findArticleById(id);
        if(article==null) throw new ApiException(404,"文章不存在或已删除");
        return articleDetail(actor,article);
    }

    /** 文章详情：未发布文章仅作者/管理员可见，并返回 canEdit。 */
    private ArticleView articleDetail(SessionIdentity.Principal actor,Article row) {
        boolean mine=actor!=null&&Objects.equals(actor.id(),row.getAuthorId());
        if(!"PUBLISHED".equals(row.getStatus())&&!mine&&!admin(actor)) throw new ApiException(404,"文章不存在或尚未发布");
        return ArticleView.from(row,canEditArticle(actor,row));
    }

    private boolean canEditArticle(SessionIdentity.Principal actor,Article row) {
        if(actor==null) return false;
        return admin(actor)||Objects.equals(actor.id(),row.getAuthorId());
    }

    /**
     * 科普文章维护：
     * 新建默认 DRAFT；管理员可指定状态；已发布文章被非管理员修改内容时回到 PENDING。
     */
    @Transactional
    public ArticleView saveArticle(SessionIdentity.Principal actor,Long id,ArticleRequest request) {
        boolean create=id==null;
        Article before=create?null:db.lockArticle(id);
        if(!create&&(before==null||before.getDeletedAt()!=null)) throw new ApiException(404,"文章不存在或已删除");
        if(!create&&!canEditArticle(actor,before)) throw new ApiException(403,"仅作者或管理员可编辑文章");
        String title=KnowledgeSupport.limited(KnowledgeSupport.required(request.title(),"标题"),"标题",200);
        String body=KnowledgeSupport.limited(KnowledgeSupport.required(request.body(),"正文"),"正文",20000);
        String source=KnowledgeSupport.limited(KnowledgeSupport.required(request.source(),"来源"),"来源",20000);
        String requestedStatus=KnowledgeSupport.normalize(request.status());
        String status;
        if(create) {
            status=admin(actor)&&requestedStatus!=null?articleStatus(requestedStatus):"DRAFT";
        } else if(admin(actor)&&requestedStatus!=null) {
            status=articleStatus(requestedStatus);
        } else if("PUBLISHED".equals(before.getStatus())) {
            status=PENDING;
        } else {
            status=before.getStatus();
        }
        Article values=new Article();
        values.setId(id);
        values.setTitle(title);
        values.setBody(body);
        values.setSource(source);
        values.setStatus(status);
        if(create) {
            values.setAuthorId(actor.id());
            db.insertArticle(values);
        } else {
            db.updateArticle(values);
        }
        Article after=db.findArticleById(values.getId());
        graph.ensureArticleEntity(after);
        audit.record(actor,"ARTICLE",values.getId(),before,after,create?"CREATE":"UPDATE","科普文章维护");
        return articleDetail(actor,after);
    }

    /** 作者提交文章审核：DRAFT/RETURNED -> PENDING。 */
    @Transactional
    public ArticleView submitArticle(SessionIdentity.Principal actor,long id) {
        Article before=db.lockArticle(id);
        if(before==null||before.getDeletedAt()!=null) throw new ApiException(404,"文章不存在或已删除");
        if(!canEditArticle(actor,before)) throw new ApiException(403,"仅作者或管理员可提交文章");
        if(!Set.of("DRAFT","RETURNED").contains(before.getStatus()))
            throw new ApiException(409,"仅草稿或退回文章可提交审核");
        db.updateArticleStatus(id,PENDING);
        Article after=db.findArticleById(id);
        audit.record(actor,"ARTICLE",id,before,after,"SUBMIT_REVIEW","提交科普文章审核");
        return articleDetail(actor,after);
    }

    // ==================== 知识关系 ====================

    public PageResult<RelationView> relations(SessionIdentity.Principal actor,RelationQuery query) {
        PageWindow window=KnowledgeSupport.page(query.page(),query.pageSize());
        boolean reviewer=canReview(actor);
        boolean onlyApprovedVisible=!reviewer;
        String reviewStatus=reviewer?optionalReview(query.reviewStatus()):null;
        String keyword=KnowledgeSupport.normalize(query.keyword());
        long total=db.countRelationList(keyword,query.subjectId(),query.objectId(),reviewStatus,onlyApprovedVisible);
        int valid=KnowledgeSupport.validPage(total,window);
        List<KnowledgeRelation> rows=db.findRelationList(keyword,query.subjectId(),query.objectId(),
            reviewStatus,onlyApprovedVisible,window.pageSize(),offset(valid,window.pageSize()));
        Map<Long,String> names=entityNames(rows,actor,reviewer);
        List<RelationView> items=rows.stream()
            .map(row->RelationView.from(row,names.get(row.getSubjectId()),names.get(row.getObjectId())))
            .toList();
        return PageResult.of(items,total,valid,window.pageSize());
    }

    /**
     * 一次查出关系两端节点名称；普通用户只保留自己可见的节点名称。
     * 未公开节点返回 null，前端显示“未公开节点”。
     */
    private Map<Long,String> entityNames(List<KnowledgeRelation> rows,SessionIdentity.Principal actor,boolean reviewer) {
        Set<Long> ids=new LinkedHashSet<>();
        for(KnowledgeRelation row:rows) {
            ids.add(row.getSubjectId());
            ids.add(row.getObjectId());
        }
        Map<Long,String> names=new HashMap<>();
        if(ids.isEmpty()) return names;
        for(KnowledgeEntity entity:db.findEntitiesByIds(new ArrayList<>(ids))) {
            if(reviewer||db.countEntityVisible(entity.getId(),actor.id(),false)>0) {
                names.put(entity.getId(),entity.getName());
            }
        }
        return names;
    }

    private RelationView relationDetail(KnowledgeRelation row) {
        KnowledgeEntity subject=db.findEntityById(row.getSubjectId());
        KnowledgeEntity object=db.findEntityById(row.getObjectId());
        return RelationView.from(row,subject==null?null:subject.getName(),object==null?null:object.getName());
    }

    /**
     * 知识关系维护：仅专家/管理员。
     * 只提交 reviewStatus 时走审核专用分支；完整表单才校验主体、客体和唯一性。
     */
    @Transactional
    public RelationView saveRelation(SessionIdentity.Principal actor,Long id,RelationRequest request) {
        if(!canReview(actor)) throw new ApiException(403,"仅专家或系统管理员可维护知识关系");
        boolean create=id==null;
        KnowledgeRelation before=create?null:db.lockRelation(id);
        if(!create&&(before==null||before.getDeletedAt()!=null)) throw new ApiException(404,"知识关系不存在或已删除");

        if(!create&&isReviewOnly(request)) {
            String status=reviewStatus(request.reviewStatus());
            db.updateRelationReview(id,status);
            KnowledgeRelation after=db.findRelationById(id);
            audit.record(actor,"KNOWLEDGE_RELATION",id,before,after,"UPDATE","知识关系审核状态维护");
            return relationDetail(after);
        }

        long subjectId=positiveId(request.subjectId(),"主体节点");
        long objectId=positiveId(request.objectId(),"客体节点");
        if(subjectId==objectId) throw ApiException.bad("知识关系的主体和客体不能相同");
        if(db.findEntityById(subjectId)==null||db.findEntityById(objectId)==null)
            throw ApiException.bad("知识关系的主体或客体不存在");
        String predicate=KnowledgeSupport.limited(
            KnowledgeSupport.required(request.predicate(),"关系类型"),"关系类型",64);
        String source=KnowledgeSupport.limited(KnowledgeSupport.required(request.source(),"关系来源"),"关系来源",20000);
        long excludeId=create?0:id;
        if(db.countRelationExists(subjectId,predicate,objectId,excludeId)>0)
            throw new ApiException(409,"相同知识关系已存在（含已删除历史）");

        KnowledgeRelation values=new KnowledgeRelation();
        values.setId(id);
        values.setSubjectId(subjectId);
        values.setPredicate(predicate);
        values.setObjectId(objectId);
        values.setSource(source);
        String requestedReview=KnowledgeSupport.normalize(request.reviewStatus());
        if(create) {
            values.setReviewStatus(requestedReview==null?PENDING:reviewStatus(requestedReview));
            db.insertRelation(values);
        } else {
            values.setReviewStatus(requestedReview==null?before.getReviewStatus():reviewStatus(requestedReview));
            db.updateRelation(values);
        }
        KnowledgeRelation after=db.findRelationById(values.getId());
        audit.record(actor,"KNOWLEDGE_RELATION",values.getId(),before,after,create?"CREATE":"UPDATE","知识关系维护");
        return relationDetail(after);
    }

    private static boolean isReviewOnly(RelationRequest request) {
        return request.reviewStatus()!=null
            && request.subjectId()==null
            && request.objectId()==null
            && request.predicate()==null
            && request.source()==null;
    }

    // ==================== 收藏 ====================

    /** 当前用户收藏列表：只返回未取消收藏且已审核的物种。 */
    public PageResult<FavoriteView> favorites(SessionIdentity.Principal actor,PageQuery query) {
        PageWindow window=KnowledgeSupport.page(query.page(),query.pageSize());
        long total=db.countFavorites(actor.id());
        int valid=KnowledgeSupport.validPage(total,window);
        List<FavoriteRow> rows=db.findFavoriteList(actor.id(),window.pageSize(),offset(valid,window.pageSize()));
        List<FavoriteView> items=rows.stream()
            .map(row->FavoriteView.from(row,support.speciesImageUrl(row.getSpeciesId(),row.getScientificName())))
            .toList();
        return PageResult.of(items,total,valid,window.pageSize());
    }

    /** 收藏使用 upsert，重复收藏不会产生重复行；先校验物种可见性。 */
    @Transactional
    public FavoriteStateView favoriteOn(SessionIdentity.Principal actor,long speciesId) {
        Species species=db.findSpeciesById(speciesId);
        if(species==null||!canSeeSpecies(actor,species)) throw new ApiException(404,"物种不存在或已删除");
        db.activateFavorite(actor.id(),speciesId);
        audit.success(actor,"FAVORITE","SPECIES",speciesId,new AuditDetails.Favorite(true));
        return new FavoriteStateView(String.valueOf(speciesId),true);
    }

    /** 取消收藏只把 is_active 置 0，保留历史记录。 */
    @Transactional
    public FavoriteStateView favoriteOff(SessionIdentity.Principal actor,long speciesId) {
        db.deactivateFavorite(actor.id(),speciesId);
        audit.success(actor,"UNFAVORITE","SPECIES",speciesId,new AuditDetails.Favorite(false));
        return new FavoriteStateView(String.valueOf(speciesId),false);
    }

    // ==================== 逻辑删除 ====================

    @Transactional
    public void deleteTaxon(SessionIdentity.Principal actor,long id) {
        if(!admin(actor)) throw new ApiException(403,"仅系统管理员可删除分类");
        Taxon before=db.lockTaxon(id);
        if(before==null||before.getDeletedAt()!=null) throw new ApiException(404,"记录不存在或已删除");
        if(db.countChildTaxa(id)>0||db.countSpeciesInTaxon(id)>0)
            throw new ApiException(409,"分类存在下级或物种，不能删除");
        audit.recordDeletion(actor,"TAXON",id,before,db::softDeleteTaxon,"逻辑删除，历史保留");
    }

    @Transactional
    public void deleteSpecies(SessionIdentity.Principal actor,long id) {
        Species before=db.lockSpecies(id);
        if(before==null||before.getDeletedAt()!=null) throw new ApiException(404,"记录不存在或已删除");
        if(!canReview(actor)&&!Objects.equals(actor.id(),before.getMaintainerId()))
            throw new ApiException(403,"仅维护人、专家或管理员可删除物种");
        audit.recordDeletion(actor,"SPECIES",id,before,db::softDeleteSpecies,"逻辑删除，历史保留");
    }

    @Transactional
    public void deleteArticle(SessionIdentity.Principal actor,long id) {
        Article before=db.lockArticle(id);
        if(before==null||before.getDeletedAt()!=null) throw new ApiException(404,"记录不存在或已删除");
        if(!canEditArticle(actor,before)) throw new ApiException(403,"仅作者或管理员可删除文章");
        audit.recordDeletion(actor,"ARTICLE",id,before,db::softDeleteArticle,"逻辑删除，历史保留");
    }

    @Transactional
    public void deleteRelation(SessionIdentity.Principal actor,long id) {
        if(!canReview(actor)) throw new ApiException(403,"仅专家或系统管理员可删除知识关系");
        KnowledgeRelation before=db.lockRelation(id);
        if(before==null||before.getDeletedAt()!=null) throw new ApiException(404,"记录不存在或已删除");
        audit.recordDeletion(actor,"KNOWLEDGE_RELATION",id,before,db::softDeleteRelation,"逻辑删除，历史保留");
    }

    // ==================== 批量删除 ====================

    /**
     * 批量删除：1~100 条、去重；每条用独立事务，单条失败不影响其他记录。
     * 支持分类、物种、文章、关系、收藏和问答会话。
     */
    public BatchDeleteView batchDelete(SessionIdentity.Principal actor,String resource,List<Long> ids) {
        String type=resourceType(resource);
        if(ids==null||ids.isEmpty()||ids.size()>100) throw ApiException.bad("请选择1至100条记录");
        int success=0;
        List<BatchDeleteView.Failure> failures=new ArrayList<>();
        for(Long id:new LinkedHashSet<>(ids)) {
            if(id==null||id<1) {
                failures.add(new BatchDeleteView.Failure(String.valueOf(id),"400","业务编号必须为正整数"));
                continue;
            }
            try {
                transactions.executeWithoutResult(status->deleteByResource(actor,resource,id));
                success++;
            } catch(Exception ex) {
                String message=ex.getMessage()==null?"有关联数据，删除失败":ex.getMessage();
                String code=ex instanceof ApiException api?String.valueOf(api.status):"CONFLICT";
                failures.add(new BatchDeleteView.Failure(String.valueOf(id),code,message));
            }
        }
        BatchDeleteView result=new BatchDeleteView(success,failures);
        final int successes=success;
        transactions.executeWithoutResult(status->audit.batch(
            actor,type,successes,failures.size(),result));
        return result;
    }

    private void deleteByResource(SessionIdentity.Principal actor,String resource,long id) {
        switch(resource) {
            case "taxa" -> deleteTaxon(actor,id);
            case "species" -> deleteSpecies(actor,id);
            case "articles" -> deleteArticle(actor,id);
            case "relations" -> deleteRelation(actor,id);
            case "favorites" -> favoriteOff(actor,id);
            case "chat-sessions" -> chat.deleteSession(actor,id);
            default -> throw new ApiException(404,"资源不存在");
        }
    }

    private static String resourceType(String resource) {
        return switch(String.valueOf(resource)) {
            case "taxa" -> "TAXON";
            case "species" -> "SPECIES";
            case "articles" -> "ARTICLE";
            case "relations" -> "KNOWLEDGE_RELATION";
            case "favorites" -> "FAVORITE";
            case "chat-sessions" -> "CHAT_SESSION";
            default -> throw new ApiException(404,"资源不存在");
        };
    }

    // ==================== 校验工具 ====================

    private static int offset(int validPage,int pageSize) {
        return (validPage-1)*pageSize;
    }

    private static long positiveId(Long value,String label) {
        if(value==null||value<1) throw ApiException.bad(label+"必须为正整数");
        return value;
    }

    private static String optionalCategory(String value) {
        String category=KnowledgeSupport.normalize(value);
        return category==null?null:KnowledgeSupport.oneOf(category,CATEGORIES,"物种类别必须为ANIMAL或PLANT");
    }

    private static String optionalReview(String value) {
        String status=KnowledgeSupport.normalize(value);
        return status==null?null:reviewStatus(status);
    }

    private static String reviewStatus(String value) {
        return KnowledgeSupport.oneOf(KnowledgeSupport.normalize(value),REVIEW,"审核状态无效");
    }

    private static String optionalArticleStatus(String value) {
        String status=KnowledgeSupport.normalize(value);
        return status==null?null:articleStatus(status);
    }

    private static String articleStatus(String value) {
        return KnowledgeSupport.oneOf(KnowledgeSupport.normalize(value),ARTICLE_STATUS,"文章状态无效");
    }

    /** 系统管理员：拥有分类、物种、文章、关系的全部维护权限。 */
    private static boolean admin(SessionIdentity.Principal actor) {
        return actor!=null&&actor.admin();
    }

    /** 审核人员：管理员或专家；负责待审物种、文章、关系的维护和审核。 */
    private static boolean canReview(SessionIdentity.Principal actor) {
        return actor!=null&&actor.reviewer();
    }
}
