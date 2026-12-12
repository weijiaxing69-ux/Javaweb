package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 知识图谱节点，对应 knowledge_entity 表。
 *
 * <p>SPECIES/OBSERVATION/ARTICLE 三类节点分别绑定业务对象；
 * HABITAT/FOOD/OTHER 是人工维护的独立概念节点。</p>
 */
public class KnowledgeEntity extends BaseEntity {
    /** 节点类型：SPECIES 物种、OBSERVATION 观察、ARTICLE 文章、HABITAT 生境、FOOD 食物、OTHER 其他。 */
    private String entityType;
    /** 节点显示名称，例如“大熊猫”“高山竹林”。 */
    private String name;
    /** 节点简介，可为空。 */
    private String description;
    /** 节点资料来源。 */
    private String source;
    /** 关联物种 id；仅 SPECIES 类型节点有值，与业务物种档案一一对应。 */
    private Long speciesId;
    /** 关联观察记录 id；仅 OBSERVATION 类型节点有值。 */
    private Long observationId;
    /** 关联科普文章 id；仅 ARTICLE 类型节点有值。 */
    private Long articleId;

    public String getEntityType() { return entityType; }
    public void setEntityType(String entityType) { this.entityType = entityType; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Long getSpeciesId() { return speciesId; }
    public void setSpeciesId(Long speciesId) { this.speciesId = speciesId; }
    public Long getObservationId() { return observationId; }
    public void setObservationId(Long observationId) { this.observationId = observationId; }
    public Long getArticleId() { return articleId; }
    public void setArticleId(Long articleId) { this.articleId = articleId; }
}
