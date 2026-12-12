package cn.edu.bjfu.senzhi.modules.recognition.vo;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ObservationVO(
        String observationId,
        String speciesId,
        String speciesName,
        String provisionalName,
        LocalDateTime observedAt,
        String habitat,
        BigDecimal quantity,
        String description,
        BigDecimal longitude,
        BigDecimal latitude,
        String locationSource,
        String publicRegion,
        String workAreaId,
        String executionId,
        String siteId,
        String flightId,
        String identifyTaskId,
        String visibility,
        String status,
        List<String> sampleIds,
        LocalDateTime createdAt) {

    public ObservationVO {
        sampleIds = sampleIds == null ? List.of() : List.copyOf(sampleIds);
    }
}
