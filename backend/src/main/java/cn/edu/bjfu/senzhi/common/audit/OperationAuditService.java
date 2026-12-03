package cn.edu.bjfu.senzhi.common.audit;
import cn.edu.bjfu.senzhi.common.security.AccountMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class OperationAuditService {
    private final PlatformEventMapper events;private final AccountMapper accounts;private final ObjectMapper json;
    public OperationAuditService(PlatformEventMapper events,AccountMapper accounts,ObjectMapper json){this.events=events;this.accounts=accounts;this.json=json;}
    @Transactional public void success(long actor,String role,String action,String type,Long id,Object detail){record(actor,role,action,type,id,"SUCCESS",detail);}
    @Transactional public void batch(long actor,String role,String type,int success,int failures,Object detail){record(actor,role,"BATCH_DELETE",type,null,failures==0?"SUCCESS":success==0?"FAILURE":"PARTIAL",detail);}
    void record(Long actor,String role,String action,String type,Long id,String result,Object detail){
        Map<String,Object> row=new HashMap<>();row.put("actor",actor);row.put("role",role);row.put("action",action);row.put("type",type);row.put("id",id);row.put("result",result);
        try{row.put("detail",json.writeValueAsString(detail));}catch(Exception ex){throw new IllegalArgumentException("日志数据格式错误",ex);}events.log(row);
    }
    /** Independent transaction; never includes request body, query, password or coordinates. */
    @Transactional(propagation=Propagation.REQUIRES_NEW) public void failure(HttpServletRequest request,int status){
        Long actor=null;String role=null;var session=request.getSession(false);
        if(session!=null&&session.getAttribute("currentUserId")!=null)try{long id=Long.parseLong(session.getAttribute("currentUserId").toString());if(accounts.user(id)!=null){actor=id;var roles=accounts.roles(id);role=roles.contains("SUPER_ADMIN")?"SUPER_ADMIN":roles.contains("SYSTEM_ADMIN")?"SYSTEM_ADMIN":roles.contains("ORG_MANAGER")?"ORG_MANAGER":roles.isEmpty()?null:roles.get(0);}}catch(NumberFormatException ignored){}
        record(actor,role,request.getMethod()+"_REJECTED","API",null,"FAILURE",Map.of("path",request.getRequestURI(),"httpStatus",status));
    }
}
