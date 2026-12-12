package cn.edu.bjfu.senzhi.modules.knowledge.view;

import cn.edu.bjfu.senzhi.modules.knowledge.entity.SpeciesSampleCount;
import cn.edu.bjfu.senzhi.modules.knowledge.service.KnowledgeSupport;

/** 物种样本计数视图；视图查询失败时降级为三个 0。 */
public record SpeciesSampleCountView(
    String speciesId,
    long imageCount,
    long audioCount,
    long sampleCount
) {
    public static SpeciesSampleCountView from(SpeciesSampleCount counts) {
        return new SpeciesSampleCountView(
            KnowledgeSupport.idText(counts.getSpeciesId()),
            counts.getImageCount() == null ? 0 : counts.getImageCount(),
            counts.getAudioCount() == null ? 0 : counts.getAudioCount(),
            counts.getSampleCount() == null ? 0 : counts.getSampleCount()
        );
    }

    public static SpeciesSampleCountView zero(long speciesId) {
        return new SpeciesSampleCountView(String.valueOf(speciesId), 0, 0, 0);
    }
}
