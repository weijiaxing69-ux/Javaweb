package cn.edu.bjfu.senzhi.teaching.jdbc;

/**
 * 课程示例使用的只读 JavaBean，字段与 JDBC ResultSet 一一对应。
 *
 * <p>JavaBean 规范要求：无参或全参构造、私有字段、public getter。
 * 这里字段全部 final，只提供构造器和 getter，保证从 ResultSet 读出来之后不会被修改。</p>
 */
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
