package cn.edu.bjfu.senzhi.common.audit;
import cn.edu.bjfu.senzhi.common.security.AccountMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
/**
 * 操作审计服务：把成功/失败的业务动作写入 operation_log。
 *
 * <p>审计表只记录“谁、何时、做了什么、结果如何”，detail 中放脱敏后的业务摘要，
 * 不记录密码、请求体等敏感内容。失败审计使用独立事务（REQUIRES_NEW），
 * 即使主业务回滚，失败记录也会保留。</p>
 */
@Service
@ConditionalOnProperty(name="senzhi.platform.enabled",havingValue="true")
public class OperationAuditService {
    private final PlatformEventMapper events;private final AccountMapper accounts;private final ObjectMapper json;
    public OperationAuditService(PlatformEventMapper events,AccountMapper accounts,ObjectMapper json){this.events=events;this.accounts=accounts;this.json=json;}

    /** 记录一次成功操作，例如创建、更新、删除、提问。 */
    @Transactional public void success(long actor,String role,String action,String type,Long id,Object detail){record(actor,role,action,type,id,"SUCCESS",detail);}

    /** 记录批量操作，根据成功/失败数量标记 SUCCESS、PARTIAL 或 FAILURE。 */
    @Transactional public void batch(long actor,String role,String type,int success,int failures,Object detail){record(actor,role,"BATCH_DELETE",type,null,failures==0?"SUCCESS":success==0?"FAILURE":"PARTIAL",detail);}

    /** 组装审计行并写入数据库；detail 统一序列化为 JSON。 */
    void record(Long actor,String role,String action,String type,Long id,String result,Object detail){
        Map<String,Object> row=new HashMap<>();row.put("actor",actor);row.put("role",role);row.put("action",action);row.put("type",type);row.put("id",id);row.put("result",result);
        try{row.put("detail",json.writeValueAsString(detail));}catch(Exception ex){throw new IllegalArgumentException("日志数据格式错误",ex);}events.log(row);
    }

    /**
     * 记录被拒绝的请求。独立事务；只记录路径和 HTTP 状态，
     * 不包含请求体、查询参数、密码或坐标等敏感数据。
     */
    @Transactional(propagation=Propagation.REQUIRES_NEW) public void failure(HttpServletRequest request,int status){
        Long actor=null;String role=null;var session=request.getSession(false);
        if(session!=null&&session.getAttribute("currentUserId")!=null)try{long id=Long.parseLong(session.getAttribute("currentUserId").toString());if(accounts.user(id)!=null){actor=id;var roles=accounts.roles(id);role=roles.contains("SUPER_ADMIN")?"SUPER_ADMIN":roles.contains("SYSTEM_ADMIN")?"SYSTEM_ADMIN":roles.contains("ORG_MANAGER")?"ORG_MANAGER":roles.isEmpty()?null:roles.get(0);}}catch(NumberFormatException ignored){}
        record(actor,role,request.getMethod()+"_REJECTED","API",null,"FAILURE",Map.of("path",request.getRequestURI(),"httpStatus",status));
    }
}
