package cn.edu.bjfu.senzhi.modules.fieldwork;

import cn.edu.bjfu.senzhi.modules.fieldwork.service.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BoundaryServiceTest {
    final BoundaryService service=new BoundaryService(new ObjectMapper());
    Map<String,Object> polygon(double[][] points){return Map.of("type","Polygon","coordinates",Collections.singletonList(points));}
    @Test void rejectsSelfIntersectingAndUnclosedRings(){
        assertThrows(FieldworkException.class,()->service.geometry(polygon(new double[][]{{0,0},{2,2},{0,2},{2,0},{0,0}})));
        assertThrows(FieldworkException.class,()->service.geometry(polygon(new double[][]{{0,0},{2,0},{2,2},{0,2}})));
    }
    @Test void rejectsConcaveBoundaryEscapeEvenWhenVerticesAreInside(){
        var parent=polygon(new double[][]{{0,0},{4,0},{4,4},{3,4},{3,1},{1,1},{1,4},{0,4},{0,0}});
        var child=polygon(new double[][]{{.2,3},{3.8,3},{3.8,3.5},{.2,3.5},{.2,3}});
        assertThrows(FieldworkException.class,()->service.requireInside(parent,child));
    }
    @Test void sharedEdgeIsNotOverlapButSharedAreaIs(){
        var a=polygon(new double[][]{{0,0},{1,0},{1,1},{0,1},{0,0}});
        var b=polygon(new double[][]{{1,0},{2,0},{2,1},{1,1},{1,0}});
        assertFalse(service.overlaps(a,b));assertTrue(service.overlaps(a,a));
    }
    @Test void circleMustHaveValidRadius(){assertThrows(FieldworkException.class,()->service.geometry(Map.of("type","Point","coordinates",List.of(116,40),"radiusMeters",-1)));}
}
