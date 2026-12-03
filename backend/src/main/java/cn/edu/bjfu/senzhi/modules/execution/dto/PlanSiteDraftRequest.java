package cn.edu.bjfu.senzhi.modules.execution.dto;

import java.math.BigDecimal;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteType;
import cn.edu.bjfu.senzhi.modules.execution.validation.GeoJsonGeometryValidator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.*;

/** Fields accepted for a site in an editable draft; never accepts an actor or plan status. */
public record PlanSiteDraftRequest(
        @NotBlank @Size(max = 40) String code,
        @NotBlank @Size(max = 120) String name,
        @NotNull PlanSiteType siteType,
        @NotNull @Min(0) Integer orderNo,
        @NotNull JsonNode geometry,
        @NotNull Boolean mustVisit,
        @DecimalMin("30") @DecimalMax("300") BigDecimal arrivalRadiusM,
        @DecimalMin(value = "0", inclusive = false) BigDecimal maxAccuracyM,
        @NotNull @Min(0) @Max(20) Integer minPhotos,
        @NotNull @Min(0) Integer minAudio,
        String instructions) {

    @JsonIgnore
    @AssertTrue(message = "POINT requires radius and accuracy; LINE requires mustVisit=false")
    public boolean isSiteRulesValid() {
        if (siteType == null) return true;
        if (siteType == PlanSiteType.LINE) return Boolean.FALSE.equals(mustVisit);
        return arrivalRadiusM != null && maxAccuracyM != null;
    }

    @JsonIgnore
    @AssertTrue(message = "geometry must match siteType with valid WGS84 coordinates")
    public boolean isGeometryValid() {
        if (geometry == null || siteType == null) return true;
        return siteType == PlanSiteType.POINT
                ? GeoJsonGeometryValidator.isPoint(geometry)
                : GeoJsonGeometryValidator.isLineString(geometry);
    }
}
