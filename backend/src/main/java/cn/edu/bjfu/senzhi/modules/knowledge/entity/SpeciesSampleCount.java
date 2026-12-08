package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 只读视图 v_species_sample_counts 的查询结果。
 *
 * <p>只统计已审核、未删除的样本，供物种详情页展示样本数量。</p>
 */
public class SpeciesSampleCount {
    /** 物种 id，对应视图中的 species_id。 */
    private Long speciesId;
    /** 物种中文名。 */
    private String nameZh;
    /** 物种类别：ANIMAL 动物、PLANT 植物。 */
    private String category;
    /** 该物种已审核的图片样本数量。 */
    private Long imageCount;
    /** 该物种已审核的音频样本数量。 */
    private Long audioCount;
    /** 该物种已审核的样本总数（图片 + 音频）。 */
    private Long sampleCount;

    public Long getSpeciesId() { return speciesId; }
    public void setSpeciesId(Long speciesId) { this.speciesId = speciesId; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public Long getImageCount() { return imageCount; }
    public void setImageCount(Long imageCount) { this.imageCount = imageCount; }
    public Long getAudioCount() { return audioCount; }
    public void setAudioCount(Long audioCount) { this.audioCount = audioCount; }
    public Long getSampleCount() { return sampleCount; }
    public void setSampleCount(Long sampleCount) { this.sampleCount = sampleCount; }
}
