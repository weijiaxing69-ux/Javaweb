package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 分类树节点，对应 taxon 表。
 *
 * <p>parent_id 为空表示根节点；rank_code 使用
 * KINGDOM/PHYLUM/CLASS/ORDER/FAMILY/GENUS/SPECIES/OTHER。</p>
 */
public class Taxon extends BaseEntity {
    /** 父分类 id，对应 parent_id；根节点为 null。 */
    private Long parentId;
    /** 中文名，例如“大熊猫”“食肉目”。 */
    private String nameZh;
    /** 学名，例如“Ailuropoda melanoleuca”。 */
    private String scientificName;
    /** 分类等级：KINGDOM 界、PHYLUM 门、CLASS 纲、ORDER 目、FAMILY 科、GENUS 属、SPECIES 种、OTHER 其他。 */
    private String rankCode;
    /** 分类资料来源。 */
    private String source;
    /** 同级节点间的显示顺序，数值越小越靠前。 */
    private Integer sortNo;

    public Long getParentId() { return parentId; }
    public void setParentId(Long parentId) { this.parentId = parentId; }
    public String getNameZh() { return nameZh; }
    public void setNameZh(String nameZh) { this.nameZh = nameZh; }
    public String getScientificName() { return scientificName; }
    public void setScientificName(String scientificName) { this.scientificName = scientificName; }
    public String getRankCode() { return rankCode; }
    public void setRankCode(String rankCode) { this.rankCode = rankCode; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public Integer getSortNo() { return sortNo; }
    public void setSortNo(Integer sortNo) { this.sortNo = sortNo; }
}
