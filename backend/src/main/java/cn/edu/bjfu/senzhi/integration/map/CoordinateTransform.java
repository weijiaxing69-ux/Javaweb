package cn.edu.bjfu.senzhi.integration.map;

import java.util.Locale;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

/** Converts map/device coordinates into the platform's WGS84 storage coordinate system. */
public final class CoordinateTransform {
    private static final double PI = Math.PI;
    private static final double EARTH_RADIUS = 6378245.0;
    private static final double ECCENTRICITY = 0.00669342162296594323;

    private CoordinateTransform() { }

    public static double[] toWgs84(double longitude, double latitude, String coordinateSystem) {
        String system = coordinateSystem == null ? "WGS84" : coordinateSystem.toUpperCase(Locale.ROOT);
        if ("WGS84".equals(system)) return new double[]{longitude, latitude};
        double[] gcj = "BD09".equals(system) ? bd09ToGcj02(longitude, latitude) : new double[]{longitude, latitude};
        if (!"GCJ02".equals(system) && !"BD09".equals(system)) throw new IllegalArgumentException("Unsupported coordinate system.");
        if (outsideChina(gcj[0], gcj[1])) return gcj;
        double[] guess = gcj.clone();
        for (int index = 0; index < 8; index++) {
            double[] converted = wgs84ToGcj02(guess[0], guess[1]);
            guess[0] += gcj[0] - converted[0];
            guess[1] += gcj[1] - converted[1];
        }
        return guess;
    }

    public static JsonNode geometryToWgs84(JsonNode geometry, String coordinateSystem, ObjectMapper mapper) {
        if (geometry == null || !geometry.isObject()) throw new IllegalArgumentException("Geometry must be an object.");
        String system = coordinateSystem == null ? "WGS84" : coordinateSystem.toUpperCase(Locale.ROOT);
        ObjectNode result = geometry.deepCopy();
        result.set("coordinates", convertCoordinates(geometry.get("coordinates"), system, mapper));
        return result;
    }

    private static JsonNode convertCoordinates(JsonNode node, String system, ObjectMapper mapper) {
        if (node == null || !node.isArray()) throw new IllegalArgumentException("Coordinates must be arrays.");
        if (node.size() == 2 && node.get(0).isNumber() && node.get(1).isNumber()) {
            double[] point = toWgs84(node.get(0).asDouble(), node.get(1).asDouble(), system);
            ArrayNode result = mapper.createArrayNode();
            result.add(point[0]); result.add(point[1]);
            return result;
        }
        ArrayNode result = mapper.createArrayNode();
        node.forEach(child -> result.add(convertCoordinates(child, system, mapper)));
        return result;
    }

    private static double[] bd09ToGcj02(double longitude, double latitude) {
        double x = longitude - 0.0065;
        double y = latitude - 0.006;
        double z = Math.sqrt(x * x + y * y) - 0.00002 * Math.sin(y * PI);
        double theta = Math.atan2(y, x) - 0.000003 * Math.cos(x * PI);
        return new double[]{z * Math.cos(theta), z * Math.sin(theta)};
    }

    private static boolean outsideChina(double longitude, double latitude) {
        return longitude < 72.004 || longitude > 137.8347 || latitude < 0.8293 || latitude > 55.8271;
    }

    private static double[] wgs84ToGcj02(double longitude, double latitude) {
        if (outsideChina(longitude, latitude)) return new double[]{longitude, latitude};
        double latOffset = transformLatitude(longitude - 105, latitude - 35);
        double lonOffset = transformLongitude(longitude - 105, latitude - 35);
        double radians = latitude / 180 * PI;
        double sinLat = Math.sin(radians);
        double magic = 1 - ECCENTRICITY * sinLat * sinLat;
        double sqrtMagic = Math.sqrt(magic);
        latOffset = latOffset * 180 / ((EARTH_RADIUS * (1 - ECCENTRICITY)) / (magic * sqrtMagic) * PI);
        lonOffset = lonOffset * 180 / (EARTH_RADIUS / sqrtMagic * Math.cos(radians) * PI);
        return new double[]{longitude + lonOffset, latitude + latOffset};
    }

    private static double transformLatitude(double x, double y) {
        double value = -100 + 2 * x + 3 * y + 0.2 * y * y + 0.1 * x * y + 0.2 * Math.sqrt(Math.abs(x));
        value += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3;
        value += (20 * Math.sin(y * PI) + 40 * Math.sin(y / 3 * PI)) * 2 / 3;
        return value + (160 * Math.sin(y / 12 * PI) + 320 * Math.sin(y * PI / 30)) * 2 / 3;
    }

    private static double transformLongitude(double x, double y) {
        double value = 300 + x + 2 * y + 0.1 * x * x + 0.1 * x * y + 0.1 * Math.sqrt(Math.abs(x));
        value += (20 * Math.sin(6 * x * PI) + 20 * Math.sin(2 * x * PI)) * 2 / 3;
        value += (20 * Math.sin(x * PI) + 40 * Math.sin(x / 3 * PI)) * 2 / 3;
        return value + (150 * Math.sin(x / 12 * PI) + 300 * Math.sin(x / 30 * PI)) * 2 / 3;
    }
}
