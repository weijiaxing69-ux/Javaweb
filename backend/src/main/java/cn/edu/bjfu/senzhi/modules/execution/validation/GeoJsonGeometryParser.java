package cn.edu.bjfu.senzhi.modules.execution.validation;

import com.fasterxml.jackson.databind.JsonNode;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.Geometry;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.LinearRing;
import org.locationtech.jts.geom.Polygon;
import org.springframework.stereotype.Component;

/** Converts the GeoJSON subset used by the plan editor to JTS geometries for topology checks. */
@Component
public class GeoJsonGeometryParser {
    private final GeometryFactory factory = new GeometryFactory();

    public Geometry parsePlanGeometry(JsonNode json) {
        if (json == null || !json.isObject()) throw new IllegalArgumentException("Geometry must be an object.");
        String type = json.path("type").asText();
        JsonNode coordinates = json.get("coordinates");
        return switch (type) {
            case "Point" -> factory.createPoint(parseCoordinate(coordinates));
            case "LineString" -> factory.createLineString(parsePositions(coordinates, 2));
            case "Polygon" -> parsePolygon(coordinates);
            default -> throw new IllegalArgumentException("Unsupported plan geometry type.");
        };
    }

    public Geometry parseBoundary(JsonNode json) {
        if (json == null || !json.isObject()) throw new IllegalArgumentException("Boundary must be an object.");
        String type = json.path("type").asText();
        JsonNode coordinates = json.get("coordinates");
        return switch (type) {
            case "Polygon" -> parsePolygon(coordinates);
            case "MultiPolygon" -> parseMultiPolygon(coordinates);
            default -> throw new IllegalArgumentException("Task boundary must be Polygon or MultiPolygon.");
        };
    }

    private Polygon parsePolygon(JsonNode rings) {
        if (rings == null || !rings.isArray() || rings.isEmpty()) {
            throw new IllegalArgumentException("Polygon must contain a ring.");
        }
        LinearRing shell = parseRing(rings.get(0));
        LinearRing[] holes = new LinearRing[Math.max(0, rings.size() - 1)];
        for (int index = 1; index < rings.size(); index++) holes[index - 1] = parseRing(rings.get(index));
        return factory.createPolygon(shell, holes);
    }

    private Geometry parseMultiPolygon(JsonNode polygons) {
        if (polygons == null || !polygons.isArray() || polygons.isEmpty()) {
            throw new IllegalArgumentException("MultiPolygon must contain a polygon.");
        }
        Polygon[] parsed = new Polygon[polygons.size()];
        for (int index = 0; index < polygons.size(); index++) parsed[index] = parsePolygon(polygons.get(index));
        return factory.createMultiPolygon(parsed);
    }

    private LinearRing parseRing(JsonNode positions) {
        Coordinate[] coordinates = parsePositions(positions, 4);
        Coordinate first = coordinates[0];
        Coordinate last = coordinates[coordinates.length - 1];
        if (first.x != last.x || first.y != last.y) {
            throw new IllegalArgumentException("Polygon rings must be closed.");
        }
        return factory.createLinearRing(coordinates);
    }

    private Coordinate[] parsePositions(JsonNode positions, int minimumSize) {
        if (positions == null || !positions.isArray() || positions.size() < minimumSize) {
            throw new IllegalArgumentException("Geometry has too few coordinates.");
        }
        Coordinate[] coordinates = new Coordinate[positions.size()];
        for (int index = 0; index < positions.size(); index++) {
            coordinates[index] = parseCoordinate(positions.get(index));
        }
        return coordinates;
    }

    private Coordinate parseCoordinate(JsonNode position) {
        if (position == null || !position.isArray() || position.size() != 2
                || !position.get(0).isNumber() || !position.get(1).isNumber()) {
            throw new IllegalArgumentException("WGS84 positions must be [longitude, latitude].");
        }
        double longitude = position.get(0).asDouble();
        double latitude = position.get(1).asDouble();
        if (!Double.isFinite(longitude) || !Double.isFinite(latitude)
                || longitude < -180 || longitude > 180 || latitude < -90 || latitude > 90) {
            throw new IllegalArgumentException("Coordinate is outside WGS84 longitude/latitude limits.");
        }
        return new Coordinate(longitude, latitude);
    }
}
