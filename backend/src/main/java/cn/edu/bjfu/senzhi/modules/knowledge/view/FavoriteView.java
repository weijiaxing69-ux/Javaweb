package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.FavoriteRow;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;

/** 收藏列表视图：收藏记录 + 物种摘要 + 本地图片地址。 */
public record FavoriteView(
    String id,
    String userId,
    String speciesId,
    String nameZh,
    String scientificName,
    String category,
    String reviewStatus,
    String imageUrl
) {
    public static FavoriteView from(FavoriteRow row, String imageUrl) {
        return new FavoriteView(
            KnowledgeSupport.idText(row.getId()),
            KnowledgeSupport.idText(row.getUserId()),
            KnowledgeSupport.idText(row.getSpeciesId()),
            row.getNameZh(),
            row.getScientificName(),
            row.getCategory(),
            row.getReviewStatus(),
            imageUrl
        );
    }
}
