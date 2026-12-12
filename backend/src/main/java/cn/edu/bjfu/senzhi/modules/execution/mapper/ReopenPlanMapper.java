package cn.edu.bjfu.senzhi.modules.execution.mapper;
import java.util.*;
import org.apache.ibatis.annotations.*;
@Mapper
public interface ReopenPlanMapper {
    Map<String,Object> task(long id);
    long manages(@Param("org") long org,@Param("user") long user);
    Map<String,Object> plan(long id);
    Long draft(long id);
    int nextVersion(long id);
    void insertDraft(Map<String,Object> row);
    int copySites(@Param("old") long old,@Param("next") long next);
}
