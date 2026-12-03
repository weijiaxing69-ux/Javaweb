package cn.edu.bjfu.senzhi.modules.knowledge.service;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.audit.OperationAuditService;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeMapper;
import cn.edu.bjfu.senzhi.modules.knowledge.mapper.KnowledgeSql;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class KnowledgeService {
    public static final Map<String,String> RESOURCES=Map.of(
        "taxa","taxon","species","species","articles","article","relations","knowledge_relation");
    static final String SPECIES_IMAGE_DIR="static/species-images/";
    static final String SPECIES_IMAGE_PATH="/api/knowledge/species/%d/image";
    static final Set<String> RANKS=Set.of("KINGDOM","PHYLUM","CLASS","ORDER","FAMILY","GENUS","SPECIES","OTHER");
    static final Set<String> CATEGORIES=Set.of("ANIMAL","PLANT");
    static final Set<String> REVIEW=Set.of("PENDING","APPROVED","RETURNED");
    static final Set<String> ARTICLE_STATUS=Set.of("DRAFT","PENDING","PUBLISHED","RETURNED","OFFLINE");
    static final Map<String,Integer> RANK_ORDER=Map.of(
        "KINGDOM",1,"PHYLUM",2,"CLASS",3,"ORDER",4,"FAMILY",5,"GENUS",6,"SPECIES",7,"OTHER",8);

    private final KnowledgeMapper db;
    private final KnowledgeSupport support;
    private final GraphService graph;
    private final OperationAuditService auditService;
    private final TransactionTemplate transactions;

    public KnowledgeService(KnowledgeMapper db,KnowledgeSupport support,GraphService graph,
                            OperationAuditService auditService,TransactionTemplate transactions) {
        this.db=db;this.support=support;this.graph=graph;this.auditService=auditService;this.transactions=transactions;
    }

    public String table(String resource) {
        String table=RESOURCES.get(resource);
        if(table==null) throw new ApiException(404,"资源不存在");
        return table;
    }

    public Map<String,Object> readiness() {
        db.count("taxon","1=0",Map.of());
        return Map.of("module","knowledge","database","UP");
    }

    public Map<String,Object> list(SessionIdentity.Principal actor,String resource,Map<String,String> query) {
        if("favorites".equals(resource)) return favorites(actor,query);
        String table=table(resource);
        int page=KnowledgeSupport.integer(query.getOrDefault("page","1"),1,1000000);
        int size=KnowledgeSupport.integer(query.getOrDefault("pageSize","20"),1,100);
        StringBuilder where=new StringBuilder(KnowledgeSupport.soft(table)?"deleted_at IS NULL":"1=1");
        Map<String,Object> args=new HashMap<>();
        switch(table) {
            case "taxon" -> {
                if(query.containsKey("parentId")&&!query.get("parentId").isBlank()) {
                    where.append(" AND parent_id=#{args.parentId}");args.put("parentId",KnowledgeSupport.id(query.get("parentId")));
                }
                addKeyword(where,args,query,"(name_zh LIKE #{args.keyword} OR scientific_name LIKE #{args.keyword})");
            }
            case "species" -> {
                if(!canReview(actor)) {
                    where.append(" AND review_status='APPROVED'");
                }
                if(query.containsKey("taxonId")&&!query.get("taxonId").isBlank()) {
                    where.append(" AND taxon_id=#{args.taxonId}");args.put("taxonId",KnowledgeSupport.id(query.get("taxonId")));
                }
                if(query.containsKey("category")&&!query.get("category").isBlank()) {
                    where.append(" AND category=#{args.category}");args.put("category",query.get("category"));
                }
                if(canReview(actor)&&query.containsKey("reviewStatus")&&!query.get("reviewStatus").isBlank()) {
                    where.append(" AND review_status=#{args.reviewStatus}");args.put("reviewStatus",query.get("reviewStatus"));
                }
                addKeyword(where,args,query,"(name_zh LIKE #{args.keyword} OR scientific_name LIKE #{args.keyword})");
            }
            case "article" -> {
                if("true".equals(query.get("mine"))) {
                    where.append(" AND author_id=#{args.actor}");args.put("actor",actor.id());
                } else if(!admin(actor)) where.append(" AND status='PUBLISHED'");
                if(query.containsKey("status")&&!query.get("status").isBlank()) {
                    where.append(" AND status=#{args.status}");args.put("status",query.get("status"));
                }
                addKeyword(where,args,query,"(title LIKE #{args.keyword} OR body LIKE #{args.keyword})");
            }
            case "knowledge_relation" -> {
                if(!canReview(actor)) {
                    where.append(" AND review_status='APPROVED'");
                    where.append(" AND ").append(entityVisibleSql("subject_id"));
                    where.append(" AND ").append(entityVisibleSql("object_id"));
                }
                if(query.containsKey("subjectId")&&!query.get("subjectId").isBlank()) {
                    where.append(" AND subject_id=#{args.subjectId}");args.put("subjectId",KnowledgeSupport.id(query.get("subjectId")));
                }
                if(query.containsKey("objectId")&&!query.get("objectId").isBlank()) {
                    where.append(" AND object_id=#{args.objectId}");args.put("objectId",KnowledgeSupport.id(query.get("objectId")));
                }
                if(canReview(actor)&&query.containsKey("reviewStatus")&&!query.get("reviewStatus").isBlank()) {
                    where.append(" AND review_status=#{args.reviewStatus}");args.put("reviewStatus",query.get("reviewStatus"));
                }
                addKeyword(where,args,query,"predicate LIKE #{args.keyword}");
            }
            default -> throw new ApiException(404,"资源不存在");
        }
        long total=db.count(table,where.toString(),args);
        int valid=(int)Math.min(page,Math.max(1,(total+size-1)/size));
        List<Map<String,Object>> rows=db.select(table,where.toString(),order(table),args,size,(valid-1)*size);
        if(table.equals("knowledge_relation")) enrichRelations(rows,actor);
        if(table.equals("species")) addSpeciesImageUrls(rows,"id","scientific_name");
        return Map.of("items",support.output(rows),"total",total,"page",valid,"pageSize",size);
    }

    public Resource speciesImage(SessionIdentity.Principal actor,long id) {
        Map<String,Object> row=db.species(id);
        if(row==null||!canSeeSpecies(actor,row)) throw new ApiException(404,"物种不存在或尚未公开");
        ClassPathResource image=speciesImageResource(row.get("scientific_name"));
        if(image==null) throw new ApiException(404,"该物种暂无本地图片");
        return image;
    }

    void addSpeciesImageUrls(List<Map<String,Object>> rows,String idKey,String scientificKey) {
        for(Map<String,Object> row:rows) {
            ClassPathResource image=speciesImageResource(row.get(scientificKey));
            if(image!=null) row.put("image_url",String.format(SPECIES_IMAGE_PATH,KnowledgeSupport.id(row.get(idKey))));
        }
    }

    ClassPathResource speciesImageResource(Object scientificName) {
        try {
            if(scientificName==null||String.valueOf(scientificName).isBlank()) return null;
            ClassPathResource image=new ClassPathResource(SPECIES_IMAGE_DIR+KnowledgeSupport.slug(String.valueOf(scientificName))+".jpg");
            return image.exists()?image:null;
        } catch(RuntimeException ex) {
            return null;
        }
    }

    void addKeyword(StringBuilder where,Map<String,Object> args,Map<String,String> query,String clause) {
        if(query.containsKey("keyword")&&!query.get("keyword").isBlank()) {
            where.append(" AND ").append(clause);
            args.put("keyword","%"+query.get("keyword").trim()+"%");
        }
    }

    String entityVisibleSql(String idColumn) {
        return "EXISTS (SELECT 1 FROM knowledge_entity e LEFT JOIN species s ON s.id=e.species_id "
            +"LEFT JOIN article a ON a.id=e.article_id WHERE e.id="+idColumn+" AND e.deleted_at IS NULL "
            +"AND (e.species_id IS NULL OR (s.deleted_at IS NULL AND s.review_status='APPROVED')) "
            +"AND (e.article_id IS NULL OR (a.deleted_at IS NULL AND a.status='PUBLISHED')))";
    }

    String order(String table) {
        return switch(table) {
            case "taxon" -> "sort_no ASC, id ASC";
            case "species" -> "name_zh ASC, id ASC";
            default -> "id DESC";
        };
    }

    public Map<String,Object> detail(SessionIdentity.Principal actor,String resource,long id) {
        String table=table(resource);
        Map<String,Object> row=raw(table,id);
        return switch(table) {
            case "taxon" -> taxonDetail(row);
            case "species" -> speciesDetail(actor,row);
            case "article" -> articleDetail(actor,row);
            case "knowledge_relation" -> relationDetail(row);
            default -> support.output(row);
        };
    }

    @Transactional
    public Map<String,Object> save(SessionIdentity.Principal actor,String resource,Long id,Map<String,Object> body) {
        return switch(table(resource)) {
            case "taxon" -> saveTaxon(actor,id,body);
            case "species" -> saveSpecies(actor,id,body);
            case "article" -> saveArticle(actor,id,body);
            case "knowledge_relation" -> saveRelation(actor,id,body);
            default -> throw new ApiException(404,"资源不支持保存");
        };
    }

    @Transactional
    public Map<String,Object> submitArticle(SessionIdentity.Principal actor,long id) {
        Map<String,Object> before=db.lock("article",id);
        if(before==null||before.get("deleted_at")!=null) throw new ApiException(404,"文章不存在或已删除");
        if(!canEditArticle(actor,before)) throw new ApiException(403,"仅作者或管理员可提交文章");
        String status=String.valueOf(before.get("status"));
        if(!Set.of("DRAFT","RETURNED").contains(status)) throw new ApiException(409,"仅草稿或退回文章可提交审核");
        db.update("article",id,Map.of("status","PENDING"));
        Map<String,Object> after=raw("article",id);
        audit(actor,"article",id,before,after,"SUBMIT_REVIEW","提交科普文章审核");
        return articleDetail(actor,after);
    }

    public Map<String,Object> favorites(SessionIdentity.Principal actor,Map<String,String> query) {
        int page=KnowledgeSupport.integer(query.getOrDefault("page","1"),1,1000000);
        int size=KnowledgeSupport.integer(query.getOrDefault("pageSize","20"),1,100);
        long total=db.favoriteCount(actor.id());
        int valid=(int)Math.min(page,Math.max(1,(total+size-1)/size));
        List<Map<String,Object>> rows=db.favorites(actor.id(),size,(valid-1)*size);
        addSpeciesImageUrls(rows,"species_id","scientific_name");
        return Map.of("items",support.output(rows),"total",total,"page",valid,"pageSize",size);
    }

    @Transactional
    public Map<String,Object> favoriteOn(SessionIdentity.Principal actor,long speciesId) {
        Map<String,Object> species=db.species(speciesId);
        if(species==null||!canSeeSpecies(actor,species)) throw new ApiException(404,"物种不存在或已删除");
        db.favoriteOn(actor.id(),speciesId);
        auditService.success(actor.id(),actor.role(),"FAVORITE","SPECIES",speciesId,Map.of("active",true));
        return Map.of("speciesId",String.valueOf(speciesId),"active",true);
    }

    @Transactional
    public Map<String,Object> favoriteOff(SessionIdentity.Principal actor,long speciesId) {
        db.favoriteOff(actor.id(),speciesId);
        auditService.success(actor.id(),actor.role(),"UNFAVORITE","SPECIES",speciesId,Map.of("active",false));
        return Map.of("speciesId",String.valueOf(speciesId),"active",false);
    }

    public List<Map<String,Object>> taxonTree() {
        List<Map<String,Object>> rows=db.select("taxon","deleted_at IS NULL","sort_no ASC, id ASC",Map.of(),10000,0);
        Map<Long,Map<String,Object>> nodes=new LinkedHashMap<>();
        for(Map<String,Object> row:rows) {
            Map<String,Object> node=support.output(row);
            node.put("children",new ArrayList<Map<String,Object>>());
            node.put("speciesCount",db.speciesByTaxon(KnowledgeSupport.id(row.get("id"))));
            node.put("childCount",db.taxonChildren(KnowledgeSupport.id(row.get("id"))));
            nodes.put(KnowledgeSupport.id(row.get("id")),node);
        }
        List<Map<String,Object>> roots=new ArrayList<>();
        for(Map<String,Object> row:rows) {
            long id=KnowledgeSupport.id(row.get("id"));
            Object parent=row.get("parent_id");
            Map<String,Object> node=nodes.get(id);
            if(parent==null||!nodes.containsKey(Long.parseLong(parent.toString()))) roots.add(node);
            else {
                @SuppressWarnings("unchecked")
                List<Map<String,Object>> children=(List<Map<String,Object>>)nodes.get(Long.parseLong(parent.toString())).get("children");
                children.add(node);
            }
        }
        for(Map<String,Object> root:roots) aggregateSpeciesCount(root);
        return roots;
    }

    long aggregateSpeciesCount(Map<String,Object> node) {
        long total=((Number)node.getOrDefault("speciesCount",0L)).longValue();
        @SuppressWarnings("unchecked")
        List<Map<String,Object>> children=(List<Map<String,Object>>)node.get("children");
        for(Map<String,Object> child:children) total+=aggregateSpeciesCount(child);
        node.put("speciesCount",total);
        return total;
    }

    public List<Map<String,Object>> speciesOptions() {
        return support.output(db.speciesOptions());
    }

    Map<String,Object> saveTaxon(SessionIdentity.Principal actor,Long id,Map<String,Object> body) {
        if(!admin(actor)) throw new ApiException(403,"仅系统管理员可维护分类");
        boolean create=id==null;
        Map<String,Object> values=values("taxon",body);
        Map<String,Object> before=id==null?null:db.lock("taxon",id);
        if(id!=null&&(before==null||before.get("deleted_at")!=null)) throw new ApiException(404,"分类不存在或已删除");
        Map<String,Object> row=new LinkedHashMap<>();
        if(before!=null) row.putAll(before);
        row.putAll(values);
        required(row,"name_zh scientific_name rank_code source");
        if(!RANKS.contains(String.valueOf(row.get("rank_code")))) throw ApiException.bad("分类等级无效");
        checkTaxonParent(id==null?0:id,row.get("parent_id"),row.get("rank_code"));
        if(id==null) {
            db.insert("taxon",values);
            id=KnowledgeSupport.id(values.get("id"));
        } else if(!values.isEmpty()) db.update("taxon",id,values);
        Map<String,Object> after=raw("taxon",id);
        audit(actor,"taxon",id,before,after,create?"CREATE":"UPDATE","分类维护");
        return taxonDetail(after);
    }

    Map<String,Object> taxonDetail(Map<String,Object> row) {
        Map<String,Object> result=support.output(row);
        long id=KnowledgeSupport.id(row.get("id"));
        result.put("path",support.output(db.ancestors(id)));
        result.put("speciesCount",db.speciesByTaxon(id));
        result.put("childCount",db.taxonChildren(id));
        return result;
    }

    void checkTaxonParent(long id,Object parentValue,Object rank) {
        if(parentValue==null) return;
        long parentId=KnowledgeSupport.id(parentValue);
        if(id>0&&parentId==id) throw ApiException.bad("分类不能以自身为父节点");
        Map<String,Object> parent=db.taxon(parentId);
        if(parent==null) throw ApiException.bad("父分类不存在或已删除");
        int parentRank=RANK_ORDER.getOrDefault(String.valueOf(parent.get("rank_code")),0);
        int childRank=RANK_ORDER.getOrDefault(String.valueOf(rank),0);
        if(parentRank>0&&childRank>0&&childRank!=8&&parentRank>=childRank) throw ApiException.bad("子分类等级必须低于父分类等级");
        long cursor=parentId;
        for(int guard=0;guard<100;guard++) {
            if(id>0&&cursor==id) throw ApiException.bad("分类父子关系不能形成环");
            Map<String,Object> current=db.taxon(cursor);
            if(current==null||current.get("parent_id")==null) return;
            cursor=Long.parseLong(current.get("parent_id").toString());
        }
        throw ApiException.bad("分类层级过深或存在环");
    }

    Map<String,Object> saveSpecies(SessionIdentity.Principal actor,Long id,Map<String,Object> body) {
        boolean reviewer=canReview(actor);
        if(id==null&&!reviewer) throw new ApiException(403,"仅专家或系统管理员可新建物种");
        boolean create=id==null;
        Map<String,Object> values=values("species",body);
        Map<String,Object> before=id==null?null:db.lock("species",id);
        if(id!=null&&(before==null||before.get("deleted_at")!=null)) throw new ApiException(404,"物种不存在或已删除");
        if(id!=null&&!reviewer&&!String.valueOf(actor.id()).equals(String.valueOf(before.get("maintainer_id"))))
            throw new ApiException(403,"仅维护人、专家或管理员可编辑物种");
        Map<String,Object> row=new LinkedHashMap<>();
        if(before!=null) row.putAll(before);
        row.putAll(values);
        required(row,"taxon_id name_zh scientific_name category habitat morphology introduction source");
        String category=String.valueOf(row.get("category"));
        if(!CATEGORIES.contains(category)) throw ApiException.bad("物种类别必须为ANIMAL或PLANT");
        long taxonId=KnowledgeSupport.id(row.get("taxon_id"));
        Map<String,Object> taxon=db.taxon(taxonId);
        if(taxon==null||!"SPECIES".equals(String.valueOf(taxon.get("rank_code")))) throw ApiException.bad("物种必须关联种级分类节点");
        if(db.speciesByName(String.valueOf(row.get("scientific_name")),id==null?0:id)>0) throw new ApiException(409,"学名已存在（含已删除历史）");
        if(db.speciesByTaxonUnique(taxonId,id==null?0:id)>0) throw new ApiException(409,"该分类节点已有物种档案（含已删除历史）");
        if(id==null) {
            values.put("maintainer_id",actor.id());
            if(!values.containsKey("review_status")) values.put("review_status","PENDING");
        } else {
            values.remove("maintainer_id");
            if(!reviewer) values.put("review_status","PENDING");
        }
        if(values.containsKey("review_status")&&!REVIEW.contains(String.valueOf(values.get("review_status")))) throw ApiException.bad("审核状态无效");
        if(id==null) {
            db.insert("species",values);
            id=KnowledgeSupport.id(values.get("id"));
        } else if(!values.isEmpty()) db.update("species",id,values);
        Map<String,Object> after=raw("species",id);
        graph.ensureSpeciesEntity(after);
        audit(actor,"species",id,before,after,create?"CREATE":"UPDATE","物种档案维护");
        return speciesDetail(actor,after);
    }

    Map<String,Object> speciesDetail(SessionIdentity.Principal actor,Map<String,Object> row) {
        if(!canSeeSpecies(actor,row)) throw new ApiException(404,"物种不存在或尚未公开");
        Map<String,Object> result=support.output(row);
        long id=KnowledgeSupport.id(row.get("id"));
        try {
            Map<String,Object> counts=db.sampleCounts(id);
            result.put("sampleCounts",counts==null?zeroCounts(id):support.output(counts));
        } catch(RuntimeException ex) {
            result.put("sampleCounts",zeroCounts(id));
        }
        Object taxonId=row.get("taxon_id");
        if(taxonId!=null) result.put("taxonPath",support.output(db.ancestors(Long.parseLong(taxonId.toString()))));
        if(speciesImageResource(row.get("scientific_name"))!=null) {
            result.put("imageUrl",String.format(SPECIES_IMAGE_PATH,id));
        }
        if(actor!=null) {
            Map<String,Object> favorite=db.favorite(actor.id(),id);
            Object active=favorite==null?null:favorite.get("is_active");
            result.put("favorited",Boolean.TRUE.equals(active)||"1".equals(String.valueOf(active))
                ||"true".equalsIgnoreCase(String.valueOf(active)));
        }
        result.put("canEdit",canReview(actor)||(actor!=null&&String.valueOf(actor.id()).equals(String.valueOf(row.get("maintainer_id")))));
        return result;
    }

    Map<String,Object> zeroCounts(long speciesId) {
        return Map.of("speciesId",String.valueOf(speciesId),"imageCount",0,"audioCount",0,"sampleCount",0);
    }

    boolean canSeeSpecies(SessionIdentity.Principal actor,Map<String,Object> row) {
        if("APPROVED".equals(String.valueOf(row.get("review_status")))) return true;
        if(canReview(actor)) return true;
        return actor!=null&&String.valueOf(actor.id()).equals(String.valueOf(row.get("maintainer_id")));
    }

    Map<String,Object> saveArticle(SessionIdentity.Principal actor,Long id,Map<String,Object> body) {
        boolean create=id==null;
        Map<String,Object> values=values("article",body);
        Map<String,Object> before=id==null?null:db.lock("article",id);
        if(id!=null&&(before==null||before.get("deleted_at")!=null)) throw new ApiException(404,"文章不存在或已删除");
        if(id!=null&&!canEditArticle(actor,before)) throw new ApiException(403,"仅作者或管理员可编辑文章");
        Map<String,Object> row=new LinkedHashMap<>();
        if(before!=null) row.putAll(before);
        row.putAll(values);
        required(row,"title body source");
        if(id==null) {
            values.put("author_id",actor.id());
            values.put("status",admin(actor)&&body.containsKey("status")?validArticleStatus(body.get("status")):"DRAFT");
        } else {
            values.remove("author_id");
            boolean contentChanged=values.containsKey("title")||values.containsKey("body")||values.containsKey("source");
            if(admin(actor)&&body.containsKey("status")) values.put("status",validArticleStatus(body.get("status")));
            else if(contentChanged&&"PUBLISHED".equals(String.valueOf(before.get("status")))) values.put("status","PENDING");
            else values.remove("status");
        }
        if(id==null) {
            db.insert("article",values);
            id=KnowledgeSupport.id(values.get("id"));
        } else if(!values.isEmpty()) db.update("article",id,values);
        Map<String,Object> after=raw("article",id);
        graph.ensureArticleEntity(after);
        audit(actor,"article",id,before,after,create?"CREATE":"UPDATE","科普文章维护");
        return articleDetail(actor,after);
    }

    String validArticleStatus(Object status) {
        String value=String.valueOf(status);
        if(!ARTICLE_STATUS.contains(value)) throw ApiException.bad("文章状态无效");
        return value;
    }

    Map<String,Object> articleDetail(SessionIdentity.Principal actor,Map<String,Object> row) {
        String status=String.valueOf(row.get("status"));
        boolean mine=actor!=null&&String.valueOf(actor.id()).equals(String.valueOf(row.get("author_id")));
        if(!"PUBLISHED".equals(status)&&!mine&&!admin(actor)) throw new ApiException(404,"文章不存在或尚未发布");
        Map<String,Object> result=support.output(row);
        result.put("canEdit",canEditArticle(actor,row));
        return result;
    }

    boolean canEditArticle(SessionIdentity.Principal actor,Map<String,Object> row) {
        if(actor==null) return false;
        if(admin(actor)) return true;
        return String.valueOf(actor.id()).equals(String.valueOf(row.get("author_id")));
    }

    Map<String,Object> saveRelation(SessionIdentity.Principal actor,Long id,Map<String,Object> body) {
        if(!canReview(actor)) throw new ApiException(403,"仅专家或系统管理员可维护知识关系");
        boolean create=id==null;
        Map<String,Object> values=values("knowledge_relation",body);
        Map<String,Object> before=id==null?null:db.lock("knowledge_relation",id);
        if(id!=null&&(before==null||before.get("deleted_at")!=null)) throw new ApiException(404,"知识关系不存在或已删除");
        Map<String,Object> row=new LinkedHashMap<>();
        if(before!=null) row.putAll(before);
        row.putAll(values);
        required(row,"subject_id predicate object_id source");
        long subject=KnowledgeSupport.id(row.get("subject_id"));
        long object=KnowledgeSupport.id(row.get("object_id"));
        if(subject==object) throw ApiException.bad("知识关系的主体和客体不能相同");
        if(db.entity(subject)==null||db.entity(object)==null) throw ApiException.bad("知识关系的主体或客体不存在");
        String predicate=String.valueOf(row.get("predicate"));
        if(db.relationExists(subject,predicate,object,id==null?0:id)>0) throw new ApiException(409,"相同知识关系已存在（含已删除历史）");
        if(id==null&&!values.containsKey("review_status")) values.put("review_status","PENDING");
        if(values.containsKey("review_status")&&!REVIEW.contains(String.valueOf(values.get("review_status")))) throw ApiException.bad("审核状态无效");
        if(id==null) {
            db.insert("knowledge_relation",values);
            id=KnowledgeSupport.id(values.get("id"));
        } else if(!values.isEmpty()) db.update("knowledge_relation",id,values);
        Map<String,Object> after=raw("knowledge_relation",id);
        audit(actor,"knowledge_relation",id,before,after,create?"CREATE":"UPDATE","知识关系维护");
        return relationDetail(after);
    }

    Map<String,Object> relationDetail(Map<String,Object> row) {
        Map<String,Object> result=support.output(row);
        Map<String,Object> subject=db.entity(KnowledgeSupport.id(row.get("subject_id")));
        Map<String,Object> object=db.entity(KnowledgeSupport.id(row.get("object_id")));
        result.put("subjectName",subject==null?null:subject.get("name"));
        result.put("objectName",object==null?null:object.get("name"));
        return result;
    }

    void enrichRelations(List<Map<String,Object>> rows,SessionIdentity.Principal actor) {
        Set<Long> ids=new LinkedHashSet<>();
        for(Map<String,Object> row:rows) {
            ids.add(KnowledgeSupport.id(row.get("subject_id")));
            ids.add(KnowledgeSupport.id(row.get("object_id")));
        }
        if(ids.isEmpty()) return;
        boolean reviewer=canReview(actor);
        Map<Long,Map<String,Object>> entities=new HashMap<>();
        for(Map<String,Object> entity:db.entitiesByIds(new ArrayList<>(ids))) {
            long id=KnowledgeSupport.id(entity.get("id"));
            if(reviewer||db.entityVisible(id,actor.id(),false)>0) entities.put(id,entity);
        }
        for(Map<String,Object> row:rows) {
            Map<String,Object> subject=entities.get(KnowledgeSupport.id(row.get("subject_id")));
            Map<String,Object> object=entities.get(KnowledgeSupport.id(row.get("object_id")));
            row.put("subject_name",subject==null?null:subject.get("name"));
            row.put("object_name",object==null?null:object.get("name"));
        }
    }

    @Transactional
    public void delete(SessionIdentity.Principal actor,String resource,long id) {
        String table=table(resource);
        Map<String,Object> before=db.lock(table,id);
        if(before==null||before.get("deleted_at")!=null) throw new ApiException(404,"记录不存在或已删除");
        switch(table) {
            case "taxon" -> {
                if(!admin(actor)) throw new ApiException(403,"仅系统管理员可删除分类");
                if(db.taxonChildren(id)>0||db.speciesByTaxon(id)>0) throw new ApiException(409,"分类存在下级或物种，不能删除");
            }
            case "species" -> {
                if(!canReview(actor)&&!String.valueOf(actor.id()).equals(String.valueOf(before.get("maintainer_id")))) throw new ApiException(403,"仅维护人、专家或管理员可删除物种");
            }
            case "article" -> {
                if(!canEditArticle(actor,before)) throw new ApiException(403,"仅作者或管理员可删除文章");
            }
            case "knowledge_relation" -> {
                if(!canReview(actor)) throw new ApiException(403,"仅专家或系统管理员可删除知识关系");
            }
            default -> throw new ApiException(404,"资源不支持删除");
        }
        db.update(table,id,Map.of("deleted_at",LocalDateTime.now()));
        Map<String,Object> after=new LinkedHashMap<>(before);
        after.put("deleted_at",LocalDateTime.now());
        audit(actor,table,id,before,after,"DELETE","逻辑删除，历史保留");
    }

    public Map<String,Object> batchDelete(SessionIdentity.Principal actor,String resource,List<?> ids) {
        table(resource);
        if(ids==null||ids.isEmpty()||ids.size()>100) throw ApiException.bad("请选择1至100条记录");
        int success=0;
        List<Map<String,Object>> failures=new ArrayList<>();
        for(Object value:new LinkedHashSet<>(ids)) {
            try {
                long id=KnowledgeSupport.id(value);
                transactions.executeWithoutResult(status->delete(actor,resource,id));
                success++;
            } catch(Exception ex) {
                failures.add(Map.of("id",String.valueOf(value),
                    "code",ex instanceof ApiException api?String.valueOf(api.status):"CONFLICT",
                    "message",ex instanceof ApiException?ex.getMessage():"有关联数据，删除失败"));
            }
        }
        Map<String,Object> result=Map.of("successCount",success,"failures",failures);
        final int successes=success;
        transactions.executeWithoutResult(status->auditService.batch(actor.id(),actor.role(),table(resource).toUpperCase(Locale.ROOT),successes,failures.size(),result));
        return result;
    }

    Map<String,Object> raw(String table,long id) {
        List<Map<String,Object>> rows=db.select(table,"id=#{args.id}"+(KnowledgeSupport.soft(table)?" AND deleted_at IS NULL":""),"id",Map.of("id",id),1,0);
        if(rows.isEmpty()) throw new ApiException(404,"记录不存在或已删除");
        return rows.get(0);
    }

    Map<String,Object> values(String table,Map<String,Object> body) {
        Map<String,Object> values=new LinkedHashMap<>();
        Set<String> columns=KnowledgeSql.COLUMNS.get(table);
        if(columns==null) throw new ApiException(404,"资源不存在");
        for(Map.Entry<String,Object> entry:body.entrySet()) {
            String key=KnowledgeSupport.snake(entry.getKey());
            if(!columns.contains(key)) throw ApiException.bad("不允许修改字段："+entry.getKey());
            if(Set.of("id","created_at","updated_at","deleted_at").contains(key)) continue;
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

    void required(Map<String,Object> row,String fields) {
        for(String key:fields.split(" ")) {
            if(row.get(key)==null||String.valueOf(row.get(key)).isBlank()) throw ApiException.bad("缺少必填字段："+KnowledgeSupport.camel(key));
        }
    }

    void audit(SessionIdentity.Principal actor,String table,long id,Map<String,Object> before,
               Map<String,Object> after,String action,String reason) {
        Map<String,Object> history=new HashMap<>();
        history.put("type",table.toUpperCase(Locale.ROOT));
        history.put("id",id);
        history.put("actor",actor.id());
        history.put("role",actor.role());
        history.put("before",state(before));
        history.put("after",state(after));
        history.put("reason",reason);
        history.put("oldJson",before==null?null:support.encode(before));
        history.put("newJson",support.encode(after));
        db.history(history);
        auditService.success(actor.id(),actor.role(),action,table.toUpperCase(Locale.ROOT),id,Map.of("reason",reason));
    }

    Object state(Map<String,Object> row) {
        if(row==null) return null;
        return row.containsKey("status")?row.get("status"):row.get("review_status");
    }

    boolean admin(SessionIdentity.Principal actor) {
        return actor!=null&&actor.admin();
    }

    boolean canReview(SessionIdentity.Principal actor) {
        return actor!=null&&(actor.admin()||actor.roles().contains("EXPERT"));
    }
}
