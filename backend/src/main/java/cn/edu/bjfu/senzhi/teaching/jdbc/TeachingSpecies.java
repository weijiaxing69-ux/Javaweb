package cn.edu.bjfu.senzhi.teaching.jdbc;

/** 课程示例使用的只读 JavaBean，字段与 JDBC ResultSet 一一对应。 */
public class TeachingSpecies {
    private final long id;
    private final String nameZh;
    private final String scientificName;
    private final String category;
    private final String taxonName;

    public TeachingSpecies(long id, String nameZh, String scientificName, String category, String taxonName) {
        this.id = id;
        this.nameZh = nameZh;
        this.scientificName = scientificName;
        this.category = category;
        this.taxonName = taxonName;
    }

    public long getId() {
        return id;
    }

    public String getNameZh() {
        return nameZh;
    }

    public String getScientificName() {
        return scientificName;
    }

    public String getCategory() {
        return category;
    }

    public String getTaxonName() {
        return taxonName;
    }
}
