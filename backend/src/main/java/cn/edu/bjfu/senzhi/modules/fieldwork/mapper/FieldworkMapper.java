package cn.edu.bjfu.senzhi.modules.fieldwork.mapper;

import java.util.*;
import org.apache.ibatis.annotations.*;

/** SQL identifiers are supplied only by FieldworkSql's closed resource registry. */
@Mapper
public interface FieldworkMapper {
    List<Map<String,Object>> lockSubareas(long id);
    List<Map<String,Object>> lockMembers(long id);
    long areaTaskCount(@Param("area") long area,@Param("user") long user,@Param("manager") boolean manager);
    Map<String,Object> draftSummary(long id);
    int removeAssignment(long id);
    int removeProjectArea(long id);
    Map<String,Object> lock(@Param("table") String table,@Param("id") long id);
    Long species(long id);
    List<Map<String,Object>> users(@Param("keyword") String keyword,@Param("admin") boolean admin,
        @Param("orgs") List<Long> orgs,@Param("addableOnly") boolean addableOnly);
    List<Map<String,Object>> usersByIds(@Param("ids") List<Long> ids);
    List<Map<String,Object>> select(@Param("table") String table, @Param("where") String where,
        @Param("args") Map<String,Object> args, @Param("limit") int limit, @Param("offset") int offset);
    long count(@Param("table") String table, @Param("where") String where, @Param("args") Map<String,Object> args);
    int insert(@Param("table") String table, @Param("row") Map<String,Object> row);
    int update(@Param("table") String table, @Param("id") long id, @Param("row") Map<String,Object> row);
    Map<String,Object> user(long id);
    Map<String,Object> userByName(String username);
    Map<String,Object> selectActor(@Param("identity") String identity);
    List<String> roles(long id);
    Map<String,Object> lockTask(long id);
    Long publishedPlan(@Param("taskId") long taskId,@Param("planId") long planId);
    int grantWorkerRole(@Param("userId") long userId,@Param("grantedBy") long grantedBy);
    int bumpAuthVersion(long userId);
    void history(Map<String,Object> row);
}
