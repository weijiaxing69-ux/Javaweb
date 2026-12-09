package cn.edu.bjfu.senzhi.modules.fieldwork.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record SaveWorkAreaRequest(
        @Positive Long workAreaId,
        @NotBlank @Size(max = 160) String name,
        @NotBlank String habitat,
        String keySpecies,
        @NotBlank @Size(max = 160) String adminRegion,
        @NotNull @DecimalMin("-180") @DecimalMax("180") BigDecimal centerLongitude,
        @NotNull @DecimalMin("-90") @DecimalMax("90") BigDecimal centerLatitude,
        OffsetDateTime measuredAt,
        @DecimalMin("0") @DecimalMax("100000") BigDecimal accuracyM,
        @Pattern(regexp = "WGS84|GCJ02|BD09") String coordinateSystem,
        @Pattern(regexp = "GPS|SYSTEM|MAP|MANUAL|TEST") String source,
        @Size(max = 1000) String sourceReason,
        @Pattern(regexp = "RECTANGLE|CIRCLE|POLYGON") String shapeType,
        @DecimalMin(value = "0", inclusive = false) @DecimalMax("100000") BigDecimal radiusM,
        @Positive Long managerUserId,
        @NotNull JsonNode boundary) { }
