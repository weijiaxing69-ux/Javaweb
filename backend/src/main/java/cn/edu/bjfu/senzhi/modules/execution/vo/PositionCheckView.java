package cn.edu.bjfu.senzhi.modules.execution.vo;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record PositionCheckView(
        String positionId,
        String executionId,
        String siteId,
        BigDecimal longitude,
        BigDecimal latitude,
        BigDecimal accuracyM,
        String source,
        BigDecimal distanceM,
        boolean insideScope,
        boolean accuracyOk,
        String result,
        String reason,
        OffsetDateTime measuredAt) {
}
