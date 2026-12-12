package cn.edu.bjfu.senzhi.common.security;
import cn.edu.bjfu.senzhi.common.api.ApiException;
import jakarta.servlet.http.*;
import java.security.SecureRandom;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/** One shared authenticated identity; business scopes are resolved by modules. */
@Service
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class SessionIdentity {
    public record Principal(long id,String name,List<String> roles) {
        public boolean admin(){return roles.contains("SUPER_ADMIN")||roles.contains("SYSTEM_ADMIN");}
        public boolean reviewer(){return roles.contains("EXPERT");}
        public String role(){return roles.contains("SUPER_ADMIN")?"SUPER_ADMIN":roles.contains("SYSTEM_ADMIN")?"SYSTEM_ADMIN":roles.contains("ORG_MANAGER")?"ORG_MANAGER":roles.isEmpty()?"REGISTERED_USER":roles.get(0);}
    }
    private final AccountMapper mapper;private final Map<String,Attempt> attempts=new HashMap<>();
    private record Attempt(int failures,long since) {}
    public SessionIdentity(AccountMapper mapper){this.mapper=mapper;}
    public Principal optional(HttpSession session){
        if(session==null||session.getAttribute("LOGIN_USER_ID")==null)return null;
        return current(session);
    }
    public Principal current(HttpSession session){
        if(session==null||session.getAttribute("LOGIN_USER_ID")==null)throw new ApiException(401,"请先登录");
        long id;try{id=Long.parseLong(session.getAttribute("LOGIN_USER_ID").toString());}catch(Exception ex){session.invalidate();throw new ApiException(401,"登录状态失效，请重新登录");}
        var user=mapper.user(id);
        if(user==null||!"ACTIVE".equals(user.get("status"))||!Objects.equals(session.getAttribute("authVersion"),String.valueOf(user.get("auth_version")))){session.invalidate();throw new ApiException(401,"账号或授权已变更，请重新登录");}
        return new Principal(id,String.valueOf(user.get("display_name")),mapper.roles(id));
    }
    public synchronized Map<String,Object> login(String username,String password,HttpServletRequest request){
        String origin=request.getHeader("Origin");
        if(origin!=null&&!origin.matches("https?://(localhost|127\\.0\\.0\\.1)(:[0-9]+)?")&&!origin.equals(request.getScheme()+"://"+request.getHeader("Host")))throw new ApiException(403,"不允许此来源登录");
        if(username==null||password==null||username.length()>64||password.length()>100)throw ApiException.bad("请输入有效账号与密码");
        long now=System.currentTimeMillis();attempts.entrySet().removeIf(e->now-e.getValue().since()>300000);
        String key=request.getRemoteAddr()+":"+username;Attempt attempt=attempts.get(key);
        if(attempt!=null&&attempt.failures()>=5)throw new ApiException(429,"登录失败次数过多，请5分钟后重试");
        var user=mapper.userByName(username);boolean matches=false;
        if(user!=null&&"ACTIVE".equals(user.get("status")))try{matches=new BCryptPasswordEncoder().matches(password,user.get("password_hash").toString());}catch(IllegalArgumentException ignored){}
        if(!matches){if(attempts.size()>10000)attempts.clear();attempts.put(key,new Attempt(attempt==null?1:attempt.failures()+1,attempt==null?now:attempt.since()));throw new ApiException(401,"账号或密码错误");}
        attempts.remove(key);HttpSession old=request.getSession(false);if(old!=null)old.invalidate();HttpSession session=request.getSession(true);
        session.setAttribute("LOGIN_USER_ID",((Number)user.get("id")).longValue());session.setAttribute("authVersion",String.valueOf(user.get("auth_version")));
        byte[] token=new byte[32];new SecureRandom().nextBytes(token);session.setAttribute("csrfToken",HexFormat.of().formatHex(token));return info(session);
    }
    /** 统一用户字段；csrfToken 为作业模块已有的安全扩展。 */
    public Map<String,Object> info(HttpSession session){
        var p=current(session);var user=mapper.user(p.id());Map<String,Object> info=new LinkedHashMap<>();
        info.put("id",p.id());info.put("username",user.get("username"));info.put("displayName",p.name());
        info.put("email",user.get("email"));info.put("roleCodes",p.roles());
        info.put("csrfToken",session.getAttribute("csrfToken"));return info;
    }
    public void csrf(HttpServletRequest request){var session=request.getSession(false);current(session);Object token=session.getAttribute("csrfToken");if(token==null||!Objects.equals(token,request.getHeader("X-CSRF-Token")))throw new ApiException(403,"请求校验失败，请刷新登录状态");}
    public void logout(HttpServletRequest request){csrf(request);request.getSession(false).invalidate();}
}
