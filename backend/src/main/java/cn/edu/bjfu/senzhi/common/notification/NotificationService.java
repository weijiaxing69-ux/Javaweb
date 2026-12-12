package cn.edu.bjfu.senzhi.common.notification;
import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.audit.PlatformEventMapper;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class NotificationService {
    private final PlatformEventMapper events;
    public NotificationService(PlatformEventMapper events){this.events=events;}
    @Transactional public void send(long recipient,String event,String type,long target,String content){events.notify(recipient,event,type,target,content);}
    public Map<String,Object> list(long user,boolean unread,int page,int size){
        if(page<1||size<1||size>100)throw ApiException.bad("分页参数超出范围");long total=events.notificationCount(user,unread);int valid=(int)Math.min(page,Math.max(1,(total+size-1)/size));
        return Map.of("items",events.notifications(user,unread,size,(valid-1)*size).stream().map(NotificationService::view).toList(),"total",total,"page",valid,"pageSize",size,"unreadCount",events.notificationCount(user,true));
    }
    @Transactional public void read(long user,long id){if(events.read(user,id)==0)throw new ApiException(404,"通知不存在或不属于当前账号");}
    @Transactional public int readAll(long user){return events.readAll(user);}
    public static Map<String,Object> view(Map<String,Object> row){Map<String,Object> result=new LinkedHashMap<>();row.forEach((key,value)->{StringBuilder name=new StringBuilder();boolean upper=false;for(char c:key.toCharArray()){if(c=='_')upper=true;else{name.append(upper?Character.toUpperCase(c):c);upper=false;}}Object v=value;if(v!=null&&(key.equals("id")||key.endsWith("_id")))v=v.toString();if(v instanceof Timestamp t)v=t.toLocalDateTime().atOffset(ZoneOffset.ofHours(8)).toString();if(v instanceof LocalDateTime t)v=t.atOffset(ZoneOffset.ofHours(8)).toString();result.put(name.toString(),v);});return result;}
}
