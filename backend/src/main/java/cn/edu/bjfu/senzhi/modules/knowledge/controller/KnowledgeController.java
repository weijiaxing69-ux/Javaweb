package cn.edu.bjfu.senzhi.modules.knowledge.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.common.security.SessionView;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.*;
import cn.edu.bjfu.senzhi.modules.knowledge.service.ChatService;
import cn.edu.bjfu.senzhi.modules.knowledge.service.GraphService;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeService;
import cn.edu.bjfu.senzhi.modules.knowledge.view.*;
import jakarta.servlet.http.*;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * 知识模块 HTTP 入口，统一前缀 /api/knowledge。
 *
 * <p>Controller 只做四件事：接收强类型请求、校验登录/CSRF、调用 Service、
 * 包装 ApiResponse。权限、事务、SQL 和 Map 行转换都不写在这里。</p>
 */
@RestController
@RequestMapping("/api/knowledge")
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class KnowledgeController {
    private final KnowledgeService knowledge;
    private final GraphService graph;
    private final ChatService chat;
    private final SessionIdentity identity;

    public KnowledgeController(KnowledgeService knowledge,GraphService graph,ChatService chat,SessionIdentity identity) {
        this.knowledge=knowledge;this.graph=graph;this.chat=chat;this.identity=identity;
    }

    // ---------- 登录会话：Session 由 SessionIdentity 统一维护 ----------

    @GetMapping("/status")
    public ApiResponse<ReadinessView> status() {
        return ApiResponse.ok(knowledge.readiness());
    }

    @PostMapping("/session")
    public ApiResponse<SessionView> login(@RequestBody LoginRequest body,HttpServletRequest request) {
        return ApiResponse.ok(identity.login(body.username(),body.password(),request));
    }

    @GetMapping("/session")
    public ApiResponse<SessionView> me(HttpServletRequest request) {
        return ApiResponse.ok(identity.info(request.getSession(false)));
    }

    @DeleteMapping("/session")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        identity.logout(request);
        return ApiResponse.ok(null);
    }

    // ---------- 分类树：查询所有人可看，维护仅系统管理员 ----------

    @GetMapping("/taxa")
    public ApiResponse<PageResult<TaxonView>> taxa(
        @RequestParam(required=false) String keyword,
        @RequestParam(required=false) Long parentId,
        @RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="20") int pageSize,
        HttpServletRequest request
    ) {
        actor(request);
        return ApiResponse.ok(knowledge.taxa(new TaxonQuery(keyword,parentId,page,pageSize)));
    }

    @GetMapping("/taxa/tree")
    public ApiResponse<List<TaxonView>> taxonTree(HttpServletRequest request) {
        actor(request);
        return ApiResponse.ok(knowledge.taxonTree());
    }

    @GetMapping("/taxa/{taxonId}")
    public ApiResponse<TaxonView> taxon(@PathVariable long taxonId,HttpServletRequest request) {
        actor(request);
        return ApiResponse.ok(knowledge.taxon(taxonId));
    }

    @PostMapping("/taxa")
    public ApiResponse<TaxonView> createTaxon(@RequestBody TaxonRequest body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.saveTaxon(actor(request),null,body));
    }

    @PatchMapping("/taxa/{taxonId}")
    public ApiResponse<TaxonView> updateTaxon(@PathVariable long taxonId,@RequestBody TaxonRequest body,
                                              HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.saveTaxon(actor(request),taxonId,body));
    }

    @DeleteMapping("/taxa/{taxonId}")
    public ApiResponse<Void> deleteTaxon(@PathVariable long taxonId,HttpServletRequest request) {
        identity.csrf(request);
        knowledge.deleteTaxon(actor(request),taxonId);
        return ApiResponse.ok(null);
    }

    // ---------- 物种图鉴：列表/详情/图片/维护 ----------

    @GetMapping("/species")
    public ApiResponse<PageResult<SpeciesView>> species(
        @RequestParam(required=false) String keyword,
        @RequestParam(required=false) Long taxonId,
        @RequestParam(required=false) String category,
        @RequestParam(required=false) String reviewStatus,
        @RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="20") int pageSize,
        HttpServletRequest request
    ) {
        return ApiResponse.ok(knowledge.species(actor(request),
            new SpeciesQuery(keyword,taxonId,category,reviewStatus,page,pageSize)));
    }

    @GetMapping("/species/options")
    public ApiResponse<List<SpeciesView>> speciesOptions(HttpServletRequest request) {
        actor(request);
        return ApiResponse.ok(knowledge.speciesOptions());
    }

    /** 外部识别结果按学名/中文名解析成平台 speciesId；约定见模块 README。 */
    @GetMapping("/species/resolve")
    public ApiResponse<SpeciesResolveView> resolveSpecies(
        @RequestParam(required=false) String scientificName,
        @RequestParam(required=false) String nameZh,
        HttpServletRequest request
    ) {
        actor(request);
        return ApiResponse.ok(knowledge.resolveSpecies(scientificName,nameZh));
    }

    @GetMapping("/species/{speciesId}")
    public ApiResponse<SpeciesView> speciesDetail(@PathVariable long speciesId,HttpServletRequest request) {
        return ApiResponse.ok(knowledge.species(actor(request),speciesId));
    }

    /** 图片接口先校验物种可见性，再返回本地 JPEG；未审核物种不会被绕过读取。 */
    @GetMapping("/species/{speciesId}/image")
    public ResponseEntity<Resource> speciesImage(@PathVariable long speciesId,HttpServletRequest request) {
        // 已审核物种的图片允许匿名读取，兼容移动端 App/小程序原生 image 请求不带 Cookie 的情况；
        // 待审物种仍然要求登录，并由 Service 按维护人/审核角色判断可见性。
        SessionIdentity.Principal actor=identity.optional(request.getSession(false));
        Resource image=knowledge.speciesImage(actor,speciesId);
        return ResponseEntity.ok()
            .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
            .contentType(MediaType.IMAGE_JPEG)
            .body(image);
    }

    @PostMapping("/species")
    public ApiResponse<SpeciesView> createSpecies(@RequestBody SpeciesRequest body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.saveSpecies(actor(request),null,body));
    }

    @PatchMapping("/species/{speciesId}")
    public ApiResponse<SpeciesView> updateSpecies(@PathVariable long speciesId,@RequestBody SpeciesRequest body,
                                                  HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.saveSpecies(actor(request),speciesId,body));
    }

    @DeleteMapping("/species/{speciesId}")
    public ApiResponse<Void> deleteSpecies(@PathVariable long speciesId,HttpServletRequest request) {
        identity.csrf(request);
        knowledge.deleteSpecies(actor(request),speciesId);
        return ApiResponse.ok(null);
    }

    // ---------- 科普文章：草稿、提交审核、发布状态由 Service 控制 ----------

    @GetMapping("/articles")
    public ApiResponse<PageResult<ArticleView>> articles(
        @RequestParam(required=false) String keyword,
        @RequestParam(defaultValue="false") boolean mine,
        @RequestParam(required=false) String status,
        @RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="20") int pageSize,
        HttpServletRequest request
    ) {
        return ApiResponse.ok(knowledge.articles(actor(request),new ArticleQuery(keyword,mine,status,page,pageSize)));
    }

    @GetMapping("/articles/{articleId}")
    public ApiResponse<ArticleView> article(@PathVariable long articleId,HttpServletRequest request) {
        return ApiResponse.ok(knowledge.article(actor(request),articleId));
    }

    @PostMapping("/articles")
    public ApiResponse<ArticleView> createArticle(@RequestBody ArticleRequest body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.saveArticle(actor(request),null,body));
    }

    @PatchMapping("/articles/{articleId}")
    public ApiResponse<ArticleView> updateArticle(@PathVariable long articleId,@RequestBody ArticleRequest body,
                                                  HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.saveArticle(actor(request),articleId,body));
    }

    @PostMapping("/articles/{articleId}/submit")
    public ApiResponse<ArticleView> submitArticle(@PathVariable long articleId,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.submitArticle(actor(request),articleId));
    }

    @DeleteMapping("/articles/{articleId}")
    public ApiResponse<Void> deleteArticle(@PathVariable long articleId,HttpServletRequest request) {
        identity.csrf(request);
        knowledge.deleteArticle(actor(request),articleId);
        return ApiResponse.ok(null);
    }

    // ---------- 收藏：幂等收藏/取消，列表只返回已审核物种 ----------

    @GetMapping("/favorites")
    public ApiResponse<PageResult<FavoriteView>> favorites(
        @RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="20") int pageSize,
        HttpServletRequest request
    ) {
        return ApiResponse.ok(knowledge.favorites(actor(request),new PageQuery(page,pageSize)));
    }

    @PutMapping("/favorites/{speciesId}")
    public ApiResponse<FavoriteStateView> favoriteOn(@PathVariable long speciesId,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.favoriteOn(actor(request),speciesId));
    }

    @DeleteMapping("/favorites/{speciesId}")
    public ApiResponse<FavoriteStateView> favoriteOff(@PathVariable long speciesId,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.favoriteOff(actor(request),speciesId));
    }

    // ---------- 知识关系：专家/管理员维护，普通用户只看已审核且两端可见的关系 ----------

    @GetMapping("/relations")
    public ApiResponse<PageResult<RelationView>> relations(
        @RequestParam(required=false) String keyword,
        @RequestParam(required=false) Long subjectId,
        @RequestParam(required=false) Long objectId,
        @RequestParam(required=false) String reviewStatus,
        @RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="20") int pageSize,
        HttpServletRequest request
    ) {
        return ApiResponse.ok(knowledge.relations(actor(request),
            new RelationQuery(keyword,subjectId,objectId,reviewStatus,page,pageSize)));
    }

    @PostMapping("/relations")
    public ApiResponse<RelationView> createRelation(@RequestBody RelationRequest body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.saveRelation(actor(request),null,body));
    }

    @PatchMapping("/relations/{relationId}")
    public ApiResponse<RelationView> updateRelation(@PathVariable long relationId,@RequestBody RelationRequest body,
                                                    HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.saveRelation(actor(request),relationId,body));
    }

    @DeleteMapping("/relations/{relationId}")
    public ApiResponse<Void> deleteRelation(@PathVariable long relationId,HttpServletRequest request) {
        identity.csrf(request);
        knowledge.deleteRelation(actor(request),relationId);
        return ApiResponse.ok(null);
    }

    // ---------- 知识节点与关系图 ----------

    @GetMapping("/entities")
    public ApiResponse<PageResult<EntityView>> entities(
        @RequestParam(required=false) String type,
        @RequestParam(required=false) String keyword,
        @RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="20") int pageSize,
        HttpServletRequest request
    ) {
        return ApiResponse.ok(graph.listEntities(actor(request),new EntityQuery(type,keyword,page,pageSize)));
    }

    @PostMapping("/entities")
    public ApiResponse<EntityView> createEntity(@RequestBody EntityRequest body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(graph.createEntity(actor(request),body));
    }

    @PatchMapping("/entities/{entityId}")
    public ApiResponse<EntityView> updateEntity(@PathVariable long entityId,@RequestBody EntityRequest body,
                                                HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(graph.updateEntity(actor(request),entityId,body));
    }

    @DeleteMapping("/entities/{entityId}")
    public ApiResponse<Void> deleteEntity(@PathVariable long entityId,HttpServletRequest request) {
        identity.csrf(request);
        graph.deleteEntity(actor(request),entityId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/species/{speciesId}/graph")
    public ApiResponse<GraphView> speciesGraph(@PathVariable long speciesId,HttpServletRequest request) {
        return ApiResponse.ok(graph.graph(actor(request),speciesId));
    }

    // ---------- 知道问答：会话、消息和引用 ----------

    @GetMapping("/chat-sessions")
    public ApiResponse<PageResult<ChatSessionView>> chatSessions(
        @RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="20") int pageSize,
        HttpServletRequest request
    ) {
        return ApiResponse.ok(chat.listSessions(actor(request),new PageQuery(page,pageSize)));
    }

    @PostMapping("/chat-sessions")
    public ApiResponse<ChatSessionView> createChatSession(@RequestBody ChatSessionRequest body,
                                                          HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(chat.createSession(actor(request),body));
    }

    @GetMapping("/chat-sessions/{sessionId}")
    public ApiResponse<ChatSessionView> chatSession(@PathVariable long sessionId,HttpServletRequest request) {
        return ApiResponse.ok(chat.getSession(actor(request),sessionId));
    }

    @PatchMapping("/chat-sessions/{sessionId}")
    public ApiResponse<ChatSessionView> renameChatSession(@PathVariable long sessionId,
                                                          @RequestBody ChatSessionRequest body,
                                                          HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(chat.renameSession(actor(request),sessionId,body));
    }

    @DeleteMapping("/chat-sessions/{sessionId}")
    public ApiResponse<Void> deleteChatSession(@PathVariable long sessionId,HttpServletRequest request) {
        identity.csrf(request);
        chat.deleteSession(actor(request),sessionId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/chat-sessions/{sessionId}/messages")
    public ApiResponse<List<ChatMessageView>> messages(@PathVariable long sessionId,HttpServletRequest request) {
        return ApiResponse.ok(chat.messages(actor(request),sessionId));
    }

    @PostMapping("/chat-sessions/{sessionId}/messages")
    public ApiResponse<AskView> ask(@PathVariable long sessionId,@RequestBody ChatMessageRequest body,
                                    HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(chat.ask(actor(request),sessionId,body));
    }

    /** 批量删除：resource 是资源名，ids 使用 Long 列表接收。 */
    @PostMapping("/batch-delete")
    public ApiResponse<BatchDeleteView> batchDelete(@RequestBody BatchDeleteRequest body,HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(knowledge.batchDelete(actor(request),body.resource(),body.ids()));
    }

    private SessionIdentity.Principal actor(HttpServletRequest request) {
        return identity.current(request.getSession(false));
    }
}
