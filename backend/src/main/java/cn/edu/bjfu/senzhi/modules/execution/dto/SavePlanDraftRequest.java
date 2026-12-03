package cn.edu.bjfu.senzhi.modules.execution.dto;

import java.util.HashSet;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.databind.JsonNode;
import cn.edu.bjfu.senzhi.modules.execution.validation.GeoJsonGeometryValidator;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

/** Snapshot objects may be incomplete in a draft; publish validation is a separate step. */
public record SavePlanDraftRequest(
        @NotNull @PositiveOrZero Integer lockVersion,
        @NotNull JsonNode areaSnapshot,
        @NotNull JsonNode requirements,
        @NotNull JsonNode taskSnapshot,
        @NotNull List<@NotNull @Valid PlanSiteDraftRequest> sites) {

    @JsonIgnore
    @AssertTrue(message = "snapshots and requirements must be JSON objects")
    public boolean isSnapshotShapeValid() {
        return objectOrNull(areaSnapshot) && objectOrNull(requirements) && objectOrNull(taskSnapshot);
    }

    @JsonIgnore
    @AssertTrue(message = "drone draft geometry and imageRequirements have invalid shapes")
    public boolean isDroneDraftShapeValid() {
        if (requirements == null || !requirements.isObject()) return true;
        JsonNode drone = requirements.get("drone");
        if (drone == null || drone.isNull()) return true;
        if (!drone.isObject()) return false;

        JsonNode enabled = drone.get("enabled");
        if (enabled != null && !enabled.isNull() && !enabled.isBoolean()) return false;
        JsonNode imageRequirements = drone.get("imageRequirements");
        if (imageRequirements != null && !imageRequirements.isNull() && !imageRequirements.isObject()) return false;
        return optionalGeometryValid(drone.get("surveyArea"), GeoJsonGeometryValidator::isPolygon)
                && optionalGeometryValid(drone.get("takeoffPoint"), GeoJsonGeometryValidator::isPoint)
                && optionalGeometryValid(drone.get("landingPoint"), GeoJsonGeometryValidator::isPoint);
    }

    @JsonIgnore
    @AssertTrue(message = "site codes must be unique within the plan")
    public boolean isSiteCodesUnique() {
        if (sites == null) return true;
        var codes = new HashSet<String>();
        for (PlanSiteDraftRequest site : sites) {
            if (site != null && site.code() != null && !codes.add(site.code())) return false;
        }
        return true;
    }

    private static boolean objectOrNull(JsonNode node) {
        return node == null || node.isObject();
    }

    private static boolean optionalGeometryValid(JsonNode geometry,
                                                java.util.function.Predicate<JsonNode> validator) {
        return geometry == null || geometry.isNull() || validator.test(geometry);
    }
}
