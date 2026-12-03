package cn.edu.bjfu.senzhi.modules.execution.validation;

import java.math.BigDecimal;
import com.fasterxml.jackson.databind.JsonNode;

/** Structural and WGS84 coordinate checks for the GeoJSON geometry types used by execution plans. */
public final class GeoJsonGeometryValidator {
    private GeoJsonGeometryValidator() { }

    public static boolean isPoint(JsonNode geometry) {
        return hasType(geometry, "Point") && isCoordinate(geometry.get("coordinates"));
    }

    public static boolean isLineString(JsonNode geometry) {
        if (!hasType(geometry, "LineString")) return false;
        JsonNode coordinates = geometry.get("coordinates");
        if (coordinates == null || !coordinates.isArray() || coordinates.size() < 2) return false;
        for (JsonNode coordinate : coordinates) if (!isCoordinate(coordinate)) return false;
        return true;
    }

    public static boolean isPolygon(JsonNode geometry) {
        if (!hasType(geometry, "Polygon")) return false;
        JsonNode rings = geometry.get("coordinates");
        if (rings == null || !rings.isArray() || rings.isEmpty()) return false;
        for (JsonNode ring : rings) {
            if (!isClosedRing(ring)) return false;
        }
        return true;
    }

    private static boolean hasType(JsonNode geometry, String type) {
        return geometry != null && geometry.isObject() && type.equals(geometry.path("type").asText());
    }

    private static boolean isClosedRing(JsonNode ring) {
        if (ring == null || !ring.isArray() || ring.size() < 4) return false;
        JsonNode first = ring.get(0);
        JsonNode last = ring.get(ring.size() - 1);
        if (!isCoordinate(first) || !isCoordinate(last)) return false;
        for (JsonNode coordinate : ring) if (!isCoordinate(coordinate)) return false;
        return first.get(0).decimalValue().compareTo(last.get(0).decimalValue()) == 0
                && first.get(1).decimalValue().compareTo(last.get(1).decimalValue()) == 0;
    }

    private static boolean isCoordinate(JsonNode coordinate) {
        if (coordinate == null || !coordinate.isArray() || coordinate.size() != 2
                || !coordinate.get(0).isNumber() || !coordinate.get(1).isNumber()) return false;
        double longitude = coordinate.get(0).asDouble();
        double latitude = coordinate.get(1).asDouble();
        return Double.isFinite(longitude) && Double.isFinite(latitude)
                && longitude >= -180 && longitude <= 180 && latitude >= -90 && latitude <= 90;
    }
}
