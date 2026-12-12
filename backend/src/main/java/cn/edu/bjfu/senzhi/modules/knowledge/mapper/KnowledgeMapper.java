package cn.edu.bjfu.senzhi.modules.knowledge.mapper;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.*;
import java.time.LocalDateTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 知识模块 MyBatis Mapper。
 *
 * <p>这里的每个方法都直接操作实体类，不再接收表名、列名或
 * Map&lt;String,Object&gt;。SQL 放在 mapper/knowledge/KnowledgeMapper.xml 中，
 * 动态条件使用 MyBatis 的 &lt;if&gt;/&lt;choose&gt;，值仍由 #{} 绑定。</p>
 */
@Mapper
public interface KnowledgeMapper {
    // ---------- 分类 ----------
    long taxonCount();
    Taxon findTaxonById(@Param("id") long id);
    Taxon lockTaxon(@Param("id") long id);
    List<Taxon> findTaxa(@Param("keyword") String keyword,@Param("parentId") Long parentId,
        @Param("limit") int limit,@Param("offset") int offset);
    long countTaxa(@Param("keyword") String keyword,@Param("parentId") Long parentId);
    List<Taxon> findAllTaxa();
    List<Taxon> findTaxonAncestors(@Param("id") long id);
    long countChildTaxa(@Param("id") long id);
    long countSpeciesInTaxon(@Param("id") long id);
    int insertTaxon(@Param("taxon") Taxon taxon);
    int updateTaxon(@Param("taxon") Taxon taxon);
    int softDeleteTaxon(@Param("id") long id,@Param("deletedAt") LocalDateTime deletedAt);

    // ---------- 物种 ----------
    Species findSpeciesById(@Param("id") long id);
    Species lockSpecies(@Param("id") long id);
    List<Species> findSpeciesList(@Param("keyword") String keyword,@Param("taxonId") Long taxonId,
        @Param("category") String category,@Param("reviewStatus") String reviewStatus,
        @Param("approvedOnly") boolean approvedOnly,@Param("limit") int limit,@Param("offset") int offset);
    long countSpeciesList(@Param("keyword") String keyword,@Param("taxonId") Long taxonId,
        @Param("category") String category,@Param("reviewStatus") String reviewStatus,
        @Param("approvedOnly") boolean approvedOnly);
    List<Species> findSpeciesOptions();
    Species findApprovedSpeciesByScientificName(@Param("scientificName") String scientificName);
    List<Species> findApprovedSpeciesByNameZh(@Param("nameZh") String nameZh);
    long countSpeciesByName(@Param("name") String name,@Param("excludeId") long excludeId);
    long countSpeciesByTaxon(@Param("taxonId") long taxonId,@Param("excludeId") long excludeId);
    int insertSpecies(@Param("species") Species species);
    int updateSpecies(@Param("species") Species species);
    int updateSpeciesReview(@Param("id") long id,@Param("reviewStatus") String reviewStatus);
    int softDeleteSpecies(@Param("id") long id,@Param("deletedAt") LocalDateTime deletedAt);
    SpeciesSampleCount findSampleCounts(@Param("speciesId") long speciesId);

    // ---------- 科普文章 ----------
    Article findArticleById(@Param("id") long id);
    Article lockArticle(@Param("id") long id);
    List<Article> findArticleList(@Param("keyword") String keyword,@Param("mine") boolean mine,
        @Param("userId") long userId,@Param("admin") boolean admin,@Param("status") String status,
        @Param("limit") int limit,@Param("offset") int offset);
    long countArticleList(@Param("keyword") String keyword,@Param("mine") boolean mine,
        @Param("userId") long userId,@Param("admin") boolean admin,@Param("status") String status);
    int insertArticle(@Param("article") Article article);
    int updateArticle(@Param("article") Article article);
    int updateArticleStatus(@Param("id") long id,@Param("status") String status);
    int softDeleteArticle(@Param("id") long id,@Param("deletedAt") LocalDateTime deletedAt);

    // ---------- 知识节点 ----------
    KnowledgeEntity findEntityById(@Param("id") long id);
    KnowledgeEntity findEntityBySpecies(@Param("speciesId") long speciesId);
    KnowledgeEntity findEntityByArticle(@Param("articleId") long articleId);
    KnowledgeEntity findEntityByObservation(@Param("observationId") long observationId);
    long countObservationById(@Param("id") long id);
    List<KnowledgeEntity> findEntityList(@Param("type") String type,@Param("keyword") String keyword,
        @Param("limit") int limit,@Param("offset") int offset);
    long countEntityList(@Param("type") String type,@Param("keyword") String keyword);
    List<KnowledgeEntity> findEntitiesByIds(@Param("ids") List<Long> ids);
    List<KnowledgeEntity> matchEntities(@Param("keyword") String keyword);
    long countEntityVisible(@Param("id") long id,@Param("actor") long actor,@Param("reviewer") boolean reviewer);
    int insertEntity(@Param("entity") KnowledgeEntity entity);
    int updateEntity(@Param("entity") KnowledgeEntity entity);
    int restoreEntity(@Param("entity") KnowledgeEntity entity);
    int softDeleteEntity(@Param("id") long id,@Param("deletedAt") LocalDateTime deletedAt);
    long countRelationsForEntity(@Param("id") long id);

    // ---------- 知识关系 ----------
    KnowledgeRelation findRelationById(@Param("id") long id);
    KnowledgeRelation lockRelation(@Param("id") long id);
    List<KnowledgeRelation> findRelationList(@Param("keyword") String keyword,
        @Param("subjectId") Long subjectId,@Param("objectId") Long objectId,
        @Param("reviewStatus") String reviewStatus,@Param("onlyApprovedVisible") boolean onlyApprovedVisible,
        @Param("limit") int limit,@Param("offset") int offset);
    long countRelationList(@Param("keyword") String keyword,@Param("subjectId") Long subjectId,
        @Param("objectId") Long objectId,@Param("reviewStatus") String reviewStatus,
        @Param("onlyApprovedVisible") boolean onlyApprovedVisible);
    List<KnowledgeRelation> findRelationsForEntity(@Param("id") long id);
    long countRelationExists(@Param("subjectId") long subjectId,@Param("predicate") String predicate,
        @Param("objectId") long objectId,@Param("excludeId") long excludeId);
    int insertRelation(@Param("relation") KnowledgeRelation relation);
    int updateRelation(@Param("relation") KnowledgeRelation relation);
    int updateRelationReview(@Param("id") long id,@Param("reviewStatus") String reviewStatus);
    int softDeleteRelation(@Param("id") long id,@Param("deletedAt") LocalDateTime deletedAt);

    // ---------- 收藏 ----------
    Favorite findFavorite(@Param("userId") long userId,@Param("speciesId") long speciesId);
    int activateFavorite(@Param("userId") long userId,@Param("speciesId") long speciesId);
    int deactivateFavorite(@Param("userId") long userId,@Param("speciesId") long speciesId);
    List<FavoriteRow> findFavoriteList(@Param("userId") long userId,@Param("limit") int limit,
        @Param("offset") int offset);
    long countFavorites(@Param("userId") long userId);

    // ---------- 知道问答 ----------
    ChatSession findChatSessionById(@Param("id") long id);
    List<ChatSession> findChatSessions(@Param("userId") long userId,@Param("limit") int limit,
        @Param("offset") int offset);
    long countChatSessions(@Param("userId") long userId);
    int insertChatSession(@Param("session") ChatSession session);
    int updateChatSessionTitle(@Param("id") long id,@Param("title") String title);
    int softDeleteChatSession(@Param("id") long id,@Param("deletedAt") LocalDateTime deletedAt);
    long countChatMessages(@Param("sessionId") long sessionId);
    ChatMessage findChatMessageById(@Param("id") long id);
    ChatMessage findPreviousUserMessage(@Param("sessionId") long sessionId,@Param("beforeId") long beforeId);
    List<ChatMessage> findChatMessages(@Param("sessionId") long sessionId);
    int insertChatMessage(@Param("message") ChatMessage message);
    List<AnswerReference> findReferencesByMessages(@Param("ids") List<Long> ids);
    int insertReference(@Param("reference") AnswerReference reference);

    /** 写入业务变更历史；before/after 为实体序列化后的 JSON。 */
    int insertHistory(@Param("history") BusinessHistory history);
}
