package cn.edu.bjfu.senzhi.modules.fieldwork.service;

import com.fasterxml.jackson.databind.JsonNode;
import org.locationtech.jts.geom.Geometry;
import org.springframework.stereotype.Component;

@Component("fieldworkPlanSpatialValidator")
public class PlanSpatialValidator {
    private final GeoJsonGeometryParser parser;

    public PlanSpatialValidator(GeoJsonGeometryParser parser) {
        this.parser = parser;
    }

    public boolean isWithinTaskBoundary(JsonNode taskBoundary, JsonNode candidateGeometry) {
        Geometry boundary = parser.parseBoundary(taskBoundary);
        Geometry candidate = parser.parsePlanGeometry(candidateGeometry);
        if (boundary.isEmpty() || candidate.isEmpty() || !boundary.isValid() || !candidate.isValid()) return false;
        return boundary.covers(candidate);
    }

    public boolean isValidBoundary(JsonNode taskBoundary) {
        Geometry boundary = parser.parseBoundary(taskBoundary);
        return !boundary.isEmpty() && boundary.isValid() && boundary.getArea() > 0.0;
    }

    public boolean hasAreaOverlap(JsonNode first, JsonNode second) {
        Geometry left = parser.parseBoundary(first);
        Geometry right = parser.parseBoundary(second);
        return !left.isEmpty() && !right.isEmpty() && left.intersection(right).getArea() > 0.0;
    }
}
