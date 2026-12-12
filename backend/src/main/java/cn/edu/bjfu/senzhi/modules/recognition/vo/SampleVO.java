package cn.edu.bjfu.senzhi.modules.recognition.vo;

import java.time.LocalDateTime;

public record SampleVO(
        String sampleId,
        String fileId,
        String mediaType,
        String speciesId,
        String speciesName,
        String workAreaId,
        String reviewStatus,
        String visibility,
        LocalDateTime collectedAt,
        LocalDateTime createdAt,
        String contentUrl) {
}
