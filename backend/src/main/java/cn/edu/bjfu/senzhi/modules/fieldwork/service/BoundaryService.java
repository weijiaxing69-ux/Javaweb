package cn.edu.bjfu.senzhi.modules.fieldwork.service;

import com.fasterxml.jackson.databind.*;
import org.locationtech.jts.geom.*;
import org.locationtech.jts.operation.valid.IsValidOp;
import org.springframework.stereotype.Service;

/** WGS84 GeoJSON Polygon, or Point with radiusMeters for a circular area. */
@Service
public class BoundaryService {
    private final ObjectMapper json;
    private final GeometryFactory factory=new GeometryFactory();
    public BoundaryService(ObjectMapper json) { this.json=json; }
    public Geometry geometry(Object value) {
        try {
            JsonNode node=value instanceof String ? json.readTree((String)value) : json.valueToTree(value);
            String type=node.path("type").asText();
            Geometry shape;
            if(type.equals("Point")) {
                Coordinate center=coordinate(node.path("coordinates"));
                double radius=node.path("radiusMeters").asDouble(0);
                if(radius<=0 || radius>1000000 || Math.abs(center.y)>85) throw FieldworkException.bad("圆形半径须为0至1000000米，中心纬度须在±85度内");
                Coordinate[] points=new Coordinate[129];
                for(int i=0;i<128;i++) {
                    double angle=i*Math.PI/64;
                    points[i]=new Coordinate(center.x+radius*Math.cos(angle)/(111320*Math.cos(Math.toRadians(center.y))),center.y+radius*Math.sin(angle)/111320);
                    if(points[i].x < -180 || points[i].x > 180 || points[i].y < -90 || points[i].y > 90) throw FieldworkException.bad("边界超出WGS84坐标范围");
                }
                points[128]=points[0].copy(); shape=factory.createPolygon(points);
            } else if(type.equals("Polygon")) {
                JsonNode rings=node.path("coordinates");
                if(rings.size()!=1) throw FieldworkException.bad("仅支持无孔洞的单一多边形");
                JsonNode ring=rings.get(0);
                if(ring.size()<4 || ring.size()>1000) throw FieldworkException.bad("边界需4至1000个坐标，首尾闭合");
                Coordinate[] points=new Coordinate[ring.size()];
                for(int i=0;i<points.length;i++) points[i]=coordinate(ring.get(i));
                if(!points[0].equals2D(points[points.length-1])) throw FieldworkException.bad("多边形首尾必须闭合");
                shape=factory.createPolygon(points);
            } else throw FieldworkException.bad("边界须为GeoJSON Polygon或带radiusMeters的Point");
            IsValidOp valid=new IsValidOp(shape);
            if(!valid.isValid() || shape.isEmpty() || shape.getArea()<1e-12) throw FieldworkException.bad("边界无有效面积或存在自交");
            return shape;
        } catch(FieldworkException ex) { throw ex; }
        catch(Exception ex) { throw FieldworkException.bad("边界坐标格式错误"); }
    }
    private Coordinate coordinate(JsonNode p) {
        if(!p.isArray() || p.size()!=2 || !p.get(0).isNumber() || !p.get(1).isNumber()) throw FieldworkException.bad("坐标格式应为[经度,纬度]");
        double x=p.get(0).asDouble(),y=p.get(1).asDouble();
        if(!Double.isFinite(x)||!Double.isFinite(y)||x< -180||x>180||y< -90||y>90) throw FieldworkException.bad("经纬度超出范围");
        return new Coordinate(x,y);
    }
    public void requireInside(Object parent,Object child) {
        if(!geometry(parent).covers(geometry(child))) throw FieldworkException.bad("分区边界必须完全位于父作业区内");
    }

    /**
     * 由边界推导中心点：优先用几何质心，质心落在图形外（凹多边形）时退回内部点。
     * 圆形边界在几何化后就是多边形，质心即圆心。
     */
    public double[] center(Object value) {
        Geometry shape = geometry(value);
        Point point = shape.getCentroid();
        if (!shape.covers(point)) point = shape.getInteriorPoint();
        return new double[]{point.getX(), point.getY()};
    }
    public boolean overlaps(Object first,Object second) { return geometry(first).intersection(geometry(second)).getArea()>1e-12; }
}
