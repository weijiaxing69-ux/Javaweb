package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 收藏列表的联表查询结果：收藏行 + 所选物种摘要。
 *
 * <p>它只用于 Mapper 到 Service 的查询投影，不是数据库表实体。
 * 图片地址等仍由 view 层补充。</p>
 */
public class FavoriteRow {
    /** 收藏记录 id，来自 favorite 表。 */
    private Long id;
    /** 收藏用户 id。 */
    private Long userId;
    /** 被收藏的物种 id。 */
    private Long speciesId;
    /** 收藏是否有效。 */
    private Boolean isActive;
    /** 物种中文名，联表查询 species.name_zh 得到。 */
    private String nameZh;
    /** 物种学名，联表查询 species.scientific_name 得到。 */
    private String scientificName;
    /** 物种类别：ANIMAL 动物、PLANT 植物。 */
    private String category;
    /** 物种审核状态，用于判断该收藏当前是否仍可展示。 */
    private String reviewStatus;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public Long getSpeciesId() { return speciesId; }
    public void setSpeciesId(Long speciesId) { this.speciesId = speciesId; }
    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getScientificName() { return scientificName; }
    public void setScientificName(String scientificName) { this.scientificName = scientificName; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
}
