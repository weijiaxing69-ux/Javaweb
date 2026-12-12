package cn.edu.bjfu.senzhi.modules.execution.validation;

import com.fasterxml.jackson.databind.JsonNode;
import org.locationtech.jts.geom.Geometry;
import org.springframework.stereotype.Component;

@Component
public class PlanSpatialValidator {
    private final GeoJsonGeometryParser parser;

    public PlanSpatialValidator(GeoJsonGeometryParser parser) {
        this.parser = parser;
    }

    /** Returns true only when every part of the candidate geometry is covered by the task boundary. */
    public boolean isWithinTaskBoundary(JsonNode taskBoundary, JsonNode candidateGeometry) {
        Geometry boundary = parser.parseBoundary(taskBoundary);
        Geometry candidate = parser.parsePlanGeometry(candidateGeometry);
        if (boundary.isEmpty() || candidate.isEmpty() || !boundary.isValid() || !candidate.isValid()) return false;
        return boundary.covers(candidate);
    }

    public boolean isValidBoundary(JsonNode taskBoundary) {
        Geometry boundary = parser.parseBoundary(taskBoundary);
        return !boundary.isEmpty() && boundary.isValid();
    }
}
