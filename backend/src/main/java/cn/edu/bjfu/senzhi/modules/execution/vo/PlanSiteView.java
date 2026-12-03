package cn.edu.bjfu.senzhi.modules.execution.vo;

import java.math.BigDecimal;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteType;
import com.fasterxml.jackson.databind.JsonNode;

public record PlanSiteView(
        String siteId, String code, String name, PlanSiteType siteType, Integer orderNo,
        JsonNode geometry, Boolean mustVisit, BigDecimal arrivalRadiusM,
        BigDecimal maxAccuracyM, Integer minPhotos, Integer minAudio, String instructions) {
}
