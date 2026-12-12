package cn.edu.bjfu.senzhi.modules.fieldwork.service;

import cn.edu.bjfu.senzhi.modules.fieldwork.mapper.FieldworkMapper;
import jakarta.servlet.http.*;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class FieldworkIdentity {
    public record Actor(long id,String name,List<String> roles,List<Long> organizations,List<Long> managedOrganizations) {
        public boolean admin() { return roles.contains("SUPER_ADMIN")||roles.contains("SYSTEM_ADMIN"); }
        public boolean canManage(long org) { return admin()||managedOrganizations.contains(org); }
        public boolean canRead(long org) { return admin()||organizations.contains(org); }
        public String role() { return admin() ? (roles.contains("SUPER_ADMIN")?"SUPER_ADMIN":"SYSTEM_ADMIN") : managedOrganizations.isEmpty()?"FIELD_WORKER":"ORG_MANAGER"; }
    }
    private final FieldworkMapper mapper;private final SessionIdentity shared;
    public FieldworkIdentity(FieldworkMapper mapper,SessionIdentity shared){this.mapper=mapper;this.shared=shared;}
    public Actor current(HttpSession session){
        var p=shared.current(session);List<Long> orgs=new ArrayList<>(),managed=new ArrayList<>();
        for(var member:mapper.select("org_member","user_id=#{args.uid} AND status='ACTIVE' AND organization_id IN (SELECT id FROM organization WHERE deleted_at IS NULL AND status='ACTIVE')",Map.of("uid",p.id()),10000,0)){
            long org=((Number)member.get("organization_id")).longValue();orgs.add(org);if("MANAGER".equals(member.get("duty"))&&p.roles().contains("ORG_MANAGER"))managed.add(org);
        }
        if(managed.size()>1) throw new FieldworkException(403,"单位管理者只能管理一个单位，请联系系统管理员修正成员关系");
        if(!managed.isEmpty()&&!p.admin()) orgs.retainAll(managed);
        if(!p.admin()&&orgs.isEmpty()) throw new FieldworkException(403,"需要有效的单位成员身份");
        return new Actor(p.id(),p.name(),p.roles(),orgs,managed);
    }
    public Map<String,Object> login(String username,String password,HttpServletRequest request){shared.login(username,password,request);return info(request.getSession(false));}
    public Map<String,Object> info(HttpSession session){var a=current(session);return Map.of("id",a.id(),"displayName",a.name(),"roleCodes",a.roles(),"canManage",a.admin()||!a.managedOrganizations().isEmpty(),"admin",a.admin(),"organizationIds",a.organizations().stream().map(String::valueOf).toList(),"managedOrganizationIds",a.managedOrganizations().stream().map(String::valueOf).toList(),"csrfToken",session.getAttribute("csrfToken"));}
    public void csrf(HttpServletRequest request){shared.csrf(request);}
}
