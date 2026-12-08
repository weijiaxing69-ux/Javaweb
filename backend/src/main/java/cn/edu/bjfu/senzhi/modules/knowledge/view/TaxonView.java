package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.Taxon;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;
import java.util.List;

/**
 * 分类接口的响应视图。
 *
 * <p>数据库实体使用 Long 主键；视图统一转成 String，避免 JavaScript
 * 处理 BIGINT 时丢失精度。children 用于分类树，path 用于详情面包屑。</p>
 */
public record TaxonView(
    String id,
    String parentId,
    String nameZh,
    String scientificName,
    String rankCode,
    String source,
    Integer sortNo,
    String updatedAt,
    long speciesCount,
    long childCount,
    List<TaxonView> children,
    List<TaxonView> path
) {
    public static TaxonView summary(Taxon taxon) {
        return from(taxon, 0, 0, null, null);
    }

    public static TaxonView detail(Taxon taxon, long speciesCount, long childCount, List<TaxonView> path) {
        return from(taxon, speciesCount, childCount, null, path);
    }

    public static TaxonView tree(Taxon taxon, long speciesCount, long childCount, List<TaxonView> children) {
        return from(taxon, speciesCount, childCount, children, null);
    }

    public static TaxonView list(Taxon taxon) {
        return summary(taxon);
    }

    private static TaxonView from(
        Taxon taxon,
        long speciesCount,
        long childCount,
        List<TaxonView> children,
        List<TaxonView> path
    ) {
        return new TaxonView(
            KnowledgeSupport.idText(taxon.getId()),
            KnowledgeSupport.idText(taxon.getParentId()),
            taxon.getNameZh(),
            taxon.getScientificName(),
            taxon.getRankCode(),
            taxon.getSource(),
            taxon.getSortNo(),
            KnowledgeSupport.timeText(taxon.getUpdatedAt()),
            speciesCount,
            childCount,
            children,
            path
        );
    }
}
