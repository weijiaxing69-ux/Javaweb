package cn.edu.bjfu.senzhi.modules.knowledge.mapper;

import java.util.*;
import org.apache.ibatis.annotations.*;

@Mapper
public interface KnowledgeMapper {
    @SelectProvider(type=KnowledgeSql.class, method="select")
    List<Map<String,Object>> select(@Param("table") String table,@Param("where") String where,@Param("order") String order,
        @Param("args") Map<String,Object> args,@Param("limit") int limit,@Param("offset") int offset);
    @SelectProvider(type=KnowledgeSql.class, method="count")
    long count(@Param("table") String table,@Param("where") String where,@Param("args") Map<String,Object> args);
    @SelectProvider(type=KnowledgeSql.class, method="lock")
    Map<String,Object> lock(@Param("table") String table,@Param("id") long id);
    @InsertProvider(type=KnowledgeSql.class, method="insert")
    @Options(useGeneratedKeys=true,keyProperty="row.id")
    int insert(@Param("table") String table,@Param("row") Map<String,Object> row);
    @UpdateProvider(type=KnowledgeSql.class, method="update")
    int update(@Param("table") String table,@Param("id") long id,@Param("row") Map<String,Object> row);

    @Select("SELECT * FROM taxon WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> taxon(@Param("id") long id);
    @Select("SELECT * FROM species WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> species(@Param("id") long id);
    @Select("SELECT * FROM article WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> article(@Param("id") long id);
    @Select("SELECT * FROM knowledge_entity WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> entity(@Param("id") long id);
    @Select("SELECT * FROM knowledge_relation WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> relation(@Param("id") long id);
    @Select("SELECT * FROM chat_session WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> chatSession(@Param("id") long id);
    @Select("SELECT * FROM observation WHERE id=#{id} AND deleted_at IS NULL")
    Map<String,Object> observation(@Param("id") long id);
    @Select("SELECT * FROM v_species_sample_counts WHERE species_id=#{id}")
    Map<String,Object> sampleCounts(@Param("id") long id);

    @Select("WITH RECURSIVE path AS (SELECT id,parent_id,name_zh,scientific_name,rank_code,sort_no,0 AS depth FROM taxon WHERE id=#{id} AND deleted_at IS NULL UNION ALL SELECT t.id,t.parent_id,t.name_zh,t.scientific_name,t.rank_code,t.sort_no,p.depth+1 FROM taxon t JOIN path p ON t.id=p.parent_id WHERE t.deleted_at IS NULL) SELECT * FROM path ORDER BY depth DESC")
    List<Map<String,Object>> ancestors(@Param("id") long id);
    @Select("SELECT COUNT(*) FROM taxon WHERE parent_id=#{id} AND deleted_at IS NULL")
    long taxonChildren(@Param("id") long id);
    @Select("SELECT COUNT(*) FROM species WHERE taxon_id=#{id} AND deleted_at IS NULL")
    long speciesByTaxon(@Param("id") long id);
    @Select("SELECT COUNT(*) FROM species WHERE scientific_name=#{name} AND (#{id}=0 OR id<>#{id})")
    long speciesByName(@Param("name") String name,@Param("id") long id);
    @Select("SELECT COUNT(*) FROM species WHERE taxon_id=#{taxon} AND (#{id}=0 OR id<>#{id})")
    long speciesByTaxonUnique(@Param("taxon") long taxon,@Param("id") long id);
    @Select("SELECT * FROM species WHERE deleted_at IS NULL AND review_status='APPROVED' ORDER BY name_zh LIMIT 500")
    List<Map<String,Object>> speciesOptions();

    @Select("SELECT * FROM knowledge_entity WHERE species_id=#{id}")
    Map<String,Object> entityBySpecies(@Param("id") long id);
    @Select("SELECT * FROM knowledge_entity WHERE article_id=#{id}")
    Map<String,Object> entityByArticle(@Param("id") long id);
    @Select("SELECT * FROM knowledge_entity WHERE observation_id=#{id} AND deleted_at IS NULL")
    Map<String,Object> entityByObservation(@Param("id") long id);
    @Select("<script>SELECT * FROM knowledge_entity WHERE deleted_at IS NULL AND id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<Map<String,Object>> entitiesByIds(@Param("ids") List<Long> ids);
    @Select("SELECT * FROM knowledge_entity WHERE deleted_at IS NULL AND name LIKE #{keyword} ORDER BY id LIMIT 5")
    List<Map<String,Object>> matchEntitiesByName(@Param("keyword") String keyword);
    @Select("SELECT COUNT(*) FROM knowledge_entity e LEFT JOIN species s ON s.id=e.species_id LEFT JOIN article a ON a.id=e.article_id WHERE e.id=#{id} AND e.deleted_at IS NULL AND (e.species_id IS NULL OR (s.deleted_at IS NULL AND (s.review_status='APPROVED' OR #{reviewer}=TRUE OR s.maintainer_id=#{actor}))) AND (e.article_id IS NULL OR (a.deleted_at IS NULL AND (a.status='PUBLISHED' OR #{reviewer}=TRUE)))")
    long entityVisible(@Param("id") long id,@Param("actor") long actor,@Param("reviewer") boolean reviewer);
    @Select("SELECT e.* FROM knowledge_entity e LEFT JOIN species s ON s.id=e.species_id LEFT JOIN article a ON a.id=e.article_id WHERE e.deleted_at IS NULL AND (e.species_id IS NULL OR (s.deleted_at IS NULL AND s.review_status='APPROVED')) AND (e.article_id IS NULL OR (a.deleted_at IS NULL AND a.status='PUBLISHED')) AND (e.name LIKE #{keyword} OR e.description LIKE #{keyword}) ORDER BY e.id LIMIT 5")
    List<Map<String,Object>> matchEntities(@Param("keyword") String keyword);

    @Select("SELECT * FROM knowledge_relation WHERE (subject_id=#{id} OR object_id=#{id}) AND deleted_at IS NULL ORDER BY id")
    List<Map<String,Object>> relationsForEntity(@Param("id") long id);
    @Select("SELECT COUNT(*) FROM knowledge_relation WHERE (subject_id=#{id} OR object_id=#{id}) AND deleted_at IS NULL")
    long relationCountForEntity(@Param("id") long id);
    @Select("SELECT COUNT(*) FROM knowledge_relation WHERE subject_id=#{s} AND predicate=#{p} AND object_id=#{o} AND (#{id}=0 OR id<>#{id})")
    long relationExists(@Param("s") long subject,@Param("p") String predicate,@Param("o") long object,@Param("id") long id);

    @Select("SELECT * FROM favorite WHERE user_id=#{user} AND species_id=#{species}")
    Map<String,Object> favorite(@Param("user") long user,@Param("species") long species);
    @Insert("INSERT INTO favorite(user_id,species_id,is_active) VALUES(#{user},#{species},1) ON DUPLICATE KEY UPDATE is_active=1")
    int favoriteOn(@Param("user") long user,@Param("species") long species);
    @Update("UPDATE favorite SET is_active=0 WHERE user_id=#{user} AND species_id=#{species}")
    int favoriteOff(@Param("user") long user,@Param("species") long species);
    @Select("SELECT f.id,f.user_id,f.species_id,f.is_active,f.created_at,s.name_zh,s.scientific_name,s.category,s.review_status FROM favorite f JOIN species s ON s.id=f.species_id WHERE f.user_id=#{user} AND f.is_active=1 AND s.deleted_at IS NULL AND (s.review_status='APPROVED' OR s.maintainer_id=#{user}) ORDER BY f.id DESC LIMIT #{size} OFFSET #{offset}")
    List<Map<String,Object>> favorites(@Param("user") long user,@Param("size") int size,@Param("offset") int offset);
    @Select("SELECT COUNT(*) FROM favorite f JOIN species s ON s.id=f.species_id WHERE f.user_id=#{user} AND f.is_active=1 AND s.deleted_at IS NULL AND (s.review_status='APPROVED' OR s.maintainer_id=#{user})")
    long favoriteCount(@Param("user") long user);

    @Select("SELECT * FROM chat_message WHERE session_id=#{session} ORDER BY id")
    List<Map<String,Object>> chatMessages(@Param("session") long session);
    @Select("SELECT * FROM answer_reference WHERE message_id=#{message}")
    List<Map<String,Object>> references(@Param("message") long message);
    @Select("<script>SELECT * FROM answer_reference WHERE message_id IN <foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<Map<String,Object>> referencesByMessages(@Param("ids") List<Long> ids);

    @Insert("INSERT INTO business_history(target_type,target_id,actor_id,actor_role,from_state,to_state,reason,before_snapshot,after_snapshot) VALUES(#{type},#{id},#{actor},#{role},#{before},#{after},#{reason},#{oldJson},#{newJson})")
    void history(Map<String,Object> row);
}
