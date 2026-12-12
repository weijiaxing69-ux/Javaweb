package cn.edu.bjfu.senzhi.common.audit;
import java.util.*;
import org.apache.ibatis.annotations.*;
@Mapper
public interface PlatformEventMapper {
    void log(Map<String,Object> row);
    void notify(@Param("user") long user,@Param("event") String event,@Param("type") String type,@Param("id") long id,@Param("content") String content);
    List<Map<String,Object>> notifications(@Param("user") long user,@Param("unread") boolean unread,@Param("size") int size,@Param("offset") int offset);
    long notificationCount(@Param("user") long user,@Param("unread") boolean unread);
    int read(@Param("user") long user,@Param("id") long id);
    int readAll(@Param("user") long user);
    List<Map<String,Object>> logs(@Param("size") int size,@Param("offset") int offset);
    long logCount();
}
