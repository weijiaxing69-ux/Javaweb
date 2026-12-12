package cn.edu.bjfu.senzhi.modules.community.service;

import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.community.mapper.CommunityMapper;
import jakarta.servlet.http.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/**
 * 社区模块身份。从共享 SessionIdentity 派生，补充专家身份解析。
 * 角色约定与全组一致：SUPER_ADMIN/SYSTEM_ADMIN 为管理员，EXPERT 为专家。
 */
@Service
@ConditionalOnProperty(name="senzhi.community.enabled", havingValue="true")
public class CommunityIdentity {
    public record Actor(long id, String name, java.util.List<String> roles, Long expertProfileId) {
        public boolean admin() { return roles.contains("SUPER_ADMIN") || roles.contains("SYSTEM_ADMIN"); }
        public boolean expert() { return roles.contains("EXPERT") && expertProfileId != null; }
        public String role() {
            if (roles.contains("SUPER_ADMIN")) return "SUPER_ADMIN";
            if (roles.contains("SYSTEM_ADMIN")) return "SYSTEM_ADMIN";
            if (roles.contains("EXPERT")) return "EXPERT";
            if (roles.contains("ORG_MANAGER")) return "ORG_MANAGER";
            if (roles.contains("FIELD_WORKER")) return "FIELD_WORKER";
            return "REGISTERED_USER";
        }
    }
    private final SessionIdentity shared;
    private final CommunityMapper mapper;
    public CommunityIdentity(SessionIdentity shared, CommunityMapper mapper) { this.shared = shared; this.mapper = mapper; }
    public Actor reader(HttpSession session) {
        if(shared.optional(session)==null) return new Actor(0L,"游客",java.util.List.of(),null);
        return current(session);
    }
    public Actor current(HttpSession session) {
        var p = shared.current(session);
        Long expertId = null;
        if (p.roles().contains("EXPERT")) {
            var profile = mapper.expertProfile(p.id());
            if (profile != null && "ACTIVE".equals(profile.get("status"))) expertId = ((Number) profile.get("id")).longValue();
        }
        return new Actor(p.id(), p.name(), p.roles(), expertId);
    }
    public void csrf(HttpServletRequest request) { shared.csrf(request); }
}
