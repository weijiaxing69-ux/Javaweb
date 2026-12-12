package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.Species;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;
import java.util.List;

/**
 * 物种接口响应视图。
 *
 * <p>列表只需要摘要字段，详情额外带 taxonPath、sampleCounts、favorited；
 * 两者共用同一个视图，未提供的派生字段为 null，前端按需读取。</p>
 */
public record SpeciesView(
    String id,
    String taxonId,
    String nameZh,
    String scientificName,
    String category,
    String habitat,
    String morphology,
    String introduction,
    String source,
    String protectionLevel,
    String reviewStatus,
    String maintainerId,
    String imageUrl,
    Boolean canEdit,
    String updatedAt,
    List<TaxonView> taxonPath,
    SpeciesSampleCountView sampleCounts,
    Boolean favorited
) {
    public static SpeciesView list(Species species, String imageUrl, boolean canEdit) {
        return from(species, imageUrl, canEdit, null, null, null);
    }

    public static SpeciesView detail(
        Species species,
        String imageUrl,
        boolean canEdit,
        List<TaxonView> taxonPath,
        SpeciesSampleCountView sampleCounts,
        Boolean favorited
    ) {
        return from(species, imageUrl, canEdit, taxonPath, sampleCounts, favorited);
    }

    private static SpeciesView from(
        Species species,
        String imageUrl,
        boolean canEdit,
        List<TaxonView> taxonPath,
        SpeciesSampleCountView sampleCounts,
        Boolean favorited
    ) {
        return new SpeciesView(
            KnowledgeSupport.idText(species.getId()),
            KnowledgeSupport.idText(species.getTaxonId()),
            species.getNameZh(),
            species.getScientificName(),
            species.getCategory(),
            species.getHabitat(),
            species.getMorphology(),
            species.getIntroduction(),
            species.getSource(),
            species.getProtectionLevel(),
            species.getReviewStatus(),
            KnowledgeSupport.idText(species.getMaintainerId()),
            imageUrl,
            canEdit,
            KnowledgeSupport.timeText(species.getUpdatedAt()),
            taxonPath,
            sampleCounts,
            favorited
        );
    }
}
