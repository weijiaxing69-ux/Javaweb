package cn.edu.bjfu.senzhi.common.security;
import cn.edu.bjfu.senzhi.common.api.ApiException;
import jakarta.servlet.http.*;
import java.security.SecureRandom;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * 基于 HttpSession 的登录身份服务。
 *
 * <p>登录成功后只把用户 ID 和授权版本号放进 Session，角色每次请求都从数据库读取，
 * 因此管理员修改用户角色或禁用账号后，旧 Session 会立即失效。
 * 所有写操作还必须带 CSRF Token，防止其他网站借用已登录 Cookie 发起请求。</p>
 */
@Service
@ConditionalOnProperty(name="senzhi.platform.enabled",havingValue="true")
public class SessionIdentity {
    /** 当前登录人。roles 来自数据库，admin() 判断是否拥有系统管理权限。 */
    public record Principal(long id,String name,List<String> roles) {
        public boolean admin(){return roles.contains("SUPER_ADMIN")||roles.contains("SYSTEM_ADMIN");}
        public boolean reviewer(){return admin()||roles.contains("EXPERT");}
        public String role(){return roles.contains("SUPER_ADMIN")?"SUPER_ADMIN":roles.contains("SYSTEM_ADMIN")?"SYSTEM_ADMIN":roles.contains("ORG_MANAGER")?"ORG_MANAGER":roles.isEmpty()?"REGISTERED_USER":roles.get(0);}
    }
    private final AccountMapper mapper;
    /** 进程内登录失败计数：key 为“IP:用户名”，用于简单防暴力破解。 */
    private final Map<String,Attempt> attempts=new HashMap<>();
    private record Attempt(int failures,long since) {}
    public SessionIdentity(AccountMapper mapper){this.mapper=mapper;}

    /**
     * 从 Session 解析当前用户。
     * 如果账号被删除、被禁用，或 auth_version 与登录时不一致，就销毁 Session 并返回 401。
     */
    public Principal current(HttpSession session){
        if(session==null||session.getAttribute("currentUserId")==null)throw new ApiException(401,"请先登录");
        long id;try{id=Long.parseLong(session.getAttribute("currentUserId").toString());}catch(Exception ex){session.invalidate();throw new ApiException(401,"登录状态失效，请重新登录");}
        var user=mapper.user(id);
        if(user==null||!"ACTIVE".equals(user.getStatus())||!Objects.equals(session.getAttribute("authVersion"),String.valueOf(user.getAuthVersion()))){session.invalidate();throw new ApiException(401,"账号或授权已变更，请重新登录");}
        return new Principal(id,String.valueOf(user.getDisplayName()),mapper.roles(id));
    }
    /**
     * 允许匿名访问的接口使用：未登录或会话失效时返回 null，不抛 401。
     * 业务层仍必须自行判断哪些数据可以匿名读取。
     */
    public Principal optional(HttpSession session){
        if(session==null||session.getAttribute("currentUserId")==null)return null;
        try{return current(session);}catch(ApiException ex){return null;}
    }
    /**
     * 登录：校验来源、账号密码和失败次数，成功后创建全新 Session。
     * 使用 BCrypt 校验密码，数据库只保存哈希，不保存明文。
     */
    public synchronized SessionView login(String username,String password,HttpServletRequest request){
        // 只允许同源、localhost 或 127.0.0.1 来源登录，降低 CSRF/钓鱼页面借用登录接口的风险。
        String origin=request.getHeader("Origin");
        if(origin!=null&&!origin.matches("https?://(localhost|127\\.0\\.0\\.1)(:[0-9]+)?")&&!origin.equals(request.getScheme()+"://"+request.getHeader("Host")))throw new ApiException(403,"不允许此来源登录");
        if(username==null||password==null||username.length()>64||password.length()>100)throw ApiException.bad("请输入有效账号与密码");

        // 5 分钟内同一 IP + 用户名失败 5 次即暂时锁定，防止在线撞库。
        long now=System.currentTimeMillis();attempts.entrySet().removeIf(e->now-e.getValue().since()>300000);
        String key=request.getRemoteAddr()+":"+username;Attempt attempt=attempts.get(key);
        if(attempt!=null&&attempt.failures()>=5)throw new ApiException(429,"登录失败次数过多，请5分钟后重试");

        var user=mapper.userByName(username);boolean matches=false;
        if(user!=null&&"ACTIVE".equals(user.getStatus()))try{matches=new BCryptPasswordEncoder().matches(password,user.getPasswordHash());}catch(IllegalArgumentException ignored){}
        if(!matches){
            if(attempts.size()>10000)attempts.clear();
            attempts.put(key,new Attempt(attempt==null?1:attempt.failures()+1,attempt==null?now:attempt.since()));
            throw new ApiException(401,"账号或密码错误");
        }

        // 登录成功：更换 Session ID，避免会话固定攻击；旧的匿名 Session 直接作废。
        attempts.remove(key);HttpSession old=request.getSession(false);if(old!=null)old.invalidate();HttpSession session=request.getSession(true);
        session.setAttribute("currentUserId",String.valueOf(user.getId()));session.setAttribute("authVersion",String.valueOf(user.getAuthVersion()));
        // 生成 32 字节随机 CSRF Token，前端写请求需要放在 X-CSRF-Token 头里。
        byte[] token=new byte[32];new SecureRandom().nextBytes(token);session.setAttribute("csrfToken",HexFormat.of().formatHex(token));return info(session);
    }

    /** 返回当前登录人信息和 CSRF Token，供前端保存到内存。 */
    public SessionView info(HttpSession session){
        var p=current(session);
        return new SessionView(String.valueOf(p.id()),p.name(),p.roles(),p.admin(),String.valueOf(session.getAttribute("csrfToken")));
    }

    /**
     * 校验 CSRF Token。所有会修改数据的接口都在 Controller 中先调用它。
     * Token 同时存在于 Session 和请求头中，攻击者无法跨站读取 Session 内容。
     */
    public void csrf(HttpServletRequest request){var session=request.getSession(false);current(session);Object token=session.getAttribute("csrfToken");if(token==null||!Objects.equals(token,request.getHeader("X-CSRF-Token")))throw new ApiException(403,"请求校验失败，请刷新登录状态");}

    /** 退出登录：先校验 CSRF，再销毁 Session。 */
    public void logout(HttpServletRequest request){csrf(request);request.getSession(false).invalidate();}
}
