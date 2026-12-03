package cn.edu.bjfu.senzhi.common.audit;
import java.util.*;
import org.apache.ibatis.annotations.*;
@Mapper
public interface PlatformEventMapper {
    @Insert("INSERT INTO operation_log(actor_id,actor_role,action,target_type,target_id,result,detail) VALUES(#{actor},#{role},#{action},#{type},#{id},#{result},#{detail})") void log(Map<String,Object> row);
    @Insert("INSERT INTO notification(recipient_id,event_type,target_type,target_id,content) VALUES(#{user},#{event},#{type},#{id},#{content})") void notify(@Param("user") long user,@Param("event") String event,@Param("type") String type,@Param("id") long id,@Param("content") String content);
    @Select("<script>SELECT * FROM notification WHERE recipient_id=#{user}<if test='unread'> AND read_at IS NULL</if> ORDER BY id DESC LIMIT #{size} OFFSET #{offset}</script>") List<Map<String,Object>> notifications(@Param("user") long user,@Param("unread") boolean unread,@Param("size") int size,@Param("offset") int offset);
    @Select("<script>SELECT COUNT(*) FROM notification WHERE recipient_id=#{user}<if test='unread'> AND read_at IS NULL</if></script>") long notificationCount(@Param("user") long user,@Param("unread") boolean unread);
    @Update("UPDATE notification SET read_at=COALESCE(read_at,NOW(3)) WHERE id=#{id} AND recipient_id=#{user}") int read(@Param("user") long user,@Param("id") long id);
    @Select("SELECT * FROM operation_log ORDER BY id DESC LIMIT #{size} OFFSET #{offset}") List<Map<String,Object>> logs(@Param("size") int size,@Param("offset") int offset);
    @Select("SELECT COUNT(*) FROM operation_log") long logCount();
}
