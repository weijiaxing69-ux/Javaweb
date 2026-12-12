package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 物种档案，对应 species 表。
 *
 * <p>taxon_id 必须指向 SPECIES 级分类；review_status 控制公开范围。
 * 图片地址、分类路径、收藏状态等展示字段不放在实体里，由 view 层组装。</p>
 */
public class Species extends BaseEntity {
    /** 所属分类节点 id，对应 taxon_id；必须指向 rank_code=SPECIES 的“种”级节点。 */
    private Long taxonId;
    /** 物种中文名，例如“大熊猫”。 */
    private String nameZh;
    /** 物种学名，全库唯一，用于避免同一物种重复建档。 */
    private String scientificName;
    /** 物种类别：ANIMAL 动物、PLANT 植物。 */
    private String category;
    /** 生境，描述物种生活的自然环境。 */
    private String habitat;
    /** 形态特征，描述外观、体型等识别要点。 */
    private String morphology;
    /** 物种简介。 */
    private String introduction;
    /** 资料来源，说明内容依据的文献或数据库。 */
    private String source;
    /** 保护级别，可为空；按项目约定只在有明确来源时填写。 */
    private String protectionLevel;
    /** 审核状态：PENDING 待审核、APPROVED 已通过、RETURNED 已退回。 */
    private String reviewStatus;
    /** 维护人用户 id，对应 maintainer_id；负责该物种档案的编辑。 */
    private Long maintainerId;

    public Long getTaxonId() { return taxonId; }
    public void setTaxonId(Long taxonId) { this.taxonId = taxonId; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getScientificName() { return scientificName; }
    public void setScientificName(String scientificName) { this.scientificName = scientificName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getHabitat() { return habitat; }
    public void setHabitat(String habitat) { this.habitat = habitat; }
    public String getMorphology() { return morphology; }
    public void setMorphology(String morphology) { this.morphology = morphology; }
    public String getIntroduction() { return introduction; }
    public void setIntroduction(String introduction) { this.introduction = introduction; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getProtectionLevel() { return protectionLevel; }
    public void setProtectionLevel(String protectionLevel) { this.protectionLevel = protectionLevel; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public Long getMaintainerId() { return maintainerId; }
    public void setMaintainerId(Long maintainerId) { this.maintainerId = maintainerId; }
}
