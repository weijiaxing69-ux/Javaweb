package cn.edu.bjfu.senzhi.modules.execution.vo;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import com.fasterxml.jackson.databind.JsonNode;

public record SiteProgressView(
        String siteId,
        String code,
        String name,
        String siteType,
        JsonNode geometry,
        boolean mustVisit,
        BigDecimal arrivalRadiusM,
        BigDecimal maxAccuracyM,
        String arrivalResult,
        BigDecimal lastDistanceM,
        boolean lastAccuracyOk,
        OffsetDateTime lastCheckedAt) {
}
