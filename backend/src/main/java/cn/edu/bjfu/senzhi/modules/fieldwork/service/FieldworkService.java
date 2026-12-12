package cn.edu.bjfu.senzhi.modules.fieldwork.service;

import cn.edu.bjfu.senzhi.modules.fieldwork.mapper.*;
import cn.edu.bjfu.senzhi.modules.fieldwork.service.FieldworkIdentity.Actor;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import cn.edu.bjfu.senzhi.common.audit.OperationAuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class FieldworkService {
    public static final Map<String,String> RESOURCES=Map.of("organizations","organization","members","org_member","projects","project","project-work-areas","project_work_area","work-areas","work_area","subareas","subarea","tasks","field_task","assignments","task_assignee");
    private final FieldworkMapper db;
    private final ObjectMapper json;
    private final BoundaryService boundaries;
    private final TransactionTemplate transactions;
    private final OperationAuditService auditService;
    public FieldworkService(FieldworkMapper db,ObjectMapper json,BoundaryService boundaries,TransactionTemplate transactions,OperationAuditService auditService) {
        this.db=db;this.json=json;this.boundaries=boundaries;this.transactions=transactions;this.auditService=auditService;
    }
    public String table(String resource) {
        String table=RESOURCES.get(resource);
        if(table==null) throw new FieldworkException(404,"资源不存在");
        return table;
    }
    public Map<String,Object> readiness() {
        db.count("organization","1=0",Map.of());
        return Map.of("database","UP","module","fieldwork");
    }
    public static long id(Object value) {
        try { long n=Long.parseLong(String.valueOf(value)); if(n<1) throw new NumberFormatException(); return n; }
        catch(Exception ex) { throw FieldworkException.bad("业务编号必须为正整数"); }
    }
    static boolean soft(String table) { return FieldworkSql.COLUMNS.get(table).contains("deleted_at"); }
    Map<String,Object> raw(String table,long id) {
        List<Map<String,Object>> rows=db.select(table,"id=#{args.id}"+(soft(table)?" AND deleted_at IS NULL":""),Map.of("id",id),1,0);
        if(rows.isEmpty()) throw new FieldworkException(404,"记录不存在或已删除");
        return rows.get(0);
    }
    long org(String table,Map<String,Object> row) {
        return switch(table) {
            case "organization" -> id(row.get("id"));
            case "org_member","project","work_area" -> id(row.get("organization_id"));
            case "subarea" -> org("work_area",raw("work_area",id(row.get("work_area_id"))));
            case "project_work_area","field_task" -> org("project",raw("project",id(row.get("project_id"))));
            case "task_assignee" -> org("field_task",raw("field_task",id(row.get("task_id"))));
            default -> throw FieldworkException.bad("未知资源");
        };
    }
    public void read(Actor actor,String table,Map<String,Object> row) {
        if(!actor.canRead(org(table,row))) throw new FieldworkException(403,"无权访问其他单位的数据");
        if(table.equals("task_assignee"))read(actor,"field_task",raw("field_task",id(row.get("task_id"))));
        if(table.equals("field_task")&&!actor.canManage(org(table,row))&&db.count("task_assignee","task_id=#{args.task} AND user_id=#{args.user}",Map.of("task",row.get("id"),"user",actor.id()))==0)throw new FieldworkException(403,"任务未分派给当前账号");
    }
    void manage(Actor actor,String table,Map<String,Object> row) {
        if(!actor.canManage(org(table,row))) throw new FieldworkException(403,"仅本单位管理者可执行此操作");
        if(table.equals("organization") && !actor.admin()) throw new FieldworkException(403,"单位资料由系统管理员维护");
    }
    public Map<String,Object> detail(Actor actor,String resource,long id) {
        String table=table(resource); var row=raw(table,id); read(actor,table,row); return present(actor,table,row);
    }
    private String scope(Actor actor,String table) {
        if(actor.admin()) return "1=1";
        if(actor.organizations().isEmpty()) return "1=0";
        String orgs=actor.organizations().stream().map(String::valueOf).reduce((a,b)->a+","+b).orElse("0");
        return switch(table) {
            case "organization" -> "id IN ("+orgs+")";
            case "org_member","project","work_area" -> "organization_id IN ("+orgs+")";
            case "subarea" -> "work_area_id IN (SELECT id FROM work_area WHERE organization_id IN ("+orgs+") AND deleted_at IS NULL)";
            case "field_task","project_work_area" -> "project_id IN (SELECT id FROM project WHERE organization_id IN ("+orgs+") AND deleted_at IS NULL)";
            case "task_assignee" -> "task_id IN (SELECT t.id FROM field_task t JOIN project p ON p.id=t.project_id WHERE p.organization_id IN ("+orgs+") AND t.deleted_at IS NULL AND p.deleted_at IS NULL)";
            default -> "1=0";
        };
    }
    public Map<String,Object> list(Actor actor,String resource,Map<String,String> query) {
        String table=table(resource); int page=integer(query.getOrDefault("page","1"),1,1000000),size=integer(query.getOrDefault("pageSize","20"),1,100);
        String where=scope(actor,table)+(soft(table)?" AND deleted_at IS NULL":"");
        Map<String,Object> args=new HashMap<>();
        if(table.equals("field_task")&&!actor.admin()) {
            String managed=actor.managedOrganizations().stream().map(String::valueOf).reduce((a,b)->a+","+b).orElse("0");
            where+=" AND (project_id IN (SELECT id FROM project WHERE organization_id IN ("+managed+")) OR id IN (SELECT task_id FROM task_assignee WHERE user_id=#{args.self}))";args.put("self",actor.id());
        }
        if(table.equals("task_assignee")&&!actor.admin()) {
            String managed=actor.managedOrganizations().stream().map(String::valueOf).reduce((a,b)->a+","+b).orElse("0");
            where+=" AND (task_id IN (SELECT t.id FROM field_task t JOIN project p ON p.id=t.project_id WHERE p.organization_id IN ("+managed+")) OR task_id IN (SELECT own.task_id FROM (SELECT task_id,user_id FROM task_assignee) own WHERE own.user_id=#{args.self}))";args.put("self",actor.id());
        }
        for(String field:List.of("organization_id","project_id","work_area_id","task_id","user_id")) {
            String key=camel(field);
            if(query.containsKey(key)&&!query.get(key).isBlank() && FieldworkSql.COLUMNS.get(table).contains(field)) { where+=" AND `"+field+"`=#{args."+key+"}"; args.put(key,id(query.get(key))); }
        }
        if(query.containsKey("status") && !query.get("status").isBlank() && FieldworkSql.COLUMNS.get(table).contains("status")) { where+=" AND status=#{args.status}"; args.put("status",query.get("status")); }
        if(table.equals("field_task") && query.containsKey("method") && !query.get("method").isBlank()) {
            String method=query.get("method").trim().toUpperCase(Locale.ROOT);
            if(!Set.of("GROUND","DRONE").contains(method)) throw FieldworkException.bad("执行方式只能是 GROUND 或 DRONE");
            where+=" AND method=#{args.method}"; args.put("method",method);
        }
        if(query.containsKey("keyword")&&!query.get("keyword").isBlank()) {
            if(FieldworkSql.COLUMNS.get(table).contains("name")) { where+=" AND (name LIKE #{args.keyword}"+(table.equals("field_task")?" OR task_no LIKE #{args.keyword}":"")+")";args.put("keyword","%"+query.get("keyword")+"%"); }
            else if(table.equals("org_member")) { where+=" AND user_id IN (SELECT id FROM sys_user WHERE display_name LIKE #{args.keyword} OR username LIKE #{args.keyword})"; args.put("keyword","%"+query.get("keyword")+"%"); }
        }
        if("assigned".equals(query.get("scope"))&&table.equals("field_task")) { where+=" AND id IN (SELECT task_id FROM task_assignee WHERE user_id=#{args.actor})";args.put("actor",actor.id()); }
        long total=db.count(table,where,args); int validPage=(int)Math.min(page,Math.max(1,(total+size-1)/size));
        var rows=db.select(table,where,args,size,(validPage-1)*size);
        List<Map<String,Object>> items=new ArrayList<>(rows.stream().map(row->present(actor,table,row)).toList());
        // 成员列表补充账号与姓名，避免前端只显示用户编号。
        if("org_member".equals(table)&&!items.isEmpty()) {
            List<Long> userIds=items.stream().map(item->id(item.get("userId"))).distinct().toList();
            Map<Long,Map<String,Object>> users=new HashMap<>();
            for(var user:db.usersByIds(userIds)) users.put(id(user.get("id")),user);
            for(var item:items) {
                var user=users.get(id(item.get("userId")));
                if(user!=null){item.put("userName",user.get("display_name"));item.put("username",user.get("username"));}
            }
        }
        return Map.of("items",items,"total",total,"page",validPage,"pageSize",size);
    }
    int integer(String v,int min,int max) { try { int i=Integer.parseInt(v);if(i<min||i>max)throw new NumberFormatException();return i; }catch(Exception ex){throw FieldworkException.bad("分页参数超出范围");} }
    /**
     * 用户候选列表。
     *
     * <p>addableOnly=true 时只返回尚未加入任何单位的账号，供“添加成员”使用；
     * 其他场景（项目负责人、任务负责人）需要能选到本单位已有成员，因此默认返回
     * 本单位成员 + 未加入单位的账号（系统管理员不受单位限制）。</p>
     */
    public List<Map<String,Object>> users(Actor actor,String keyword,boolean addableOnly) {
        return db.users(keyword,actor.admin(),actor.organizations(),addableOnly).stream().map(this::output).toList();
    }
    @Transactional
    public Map<String,Object> save(Actor actor,String resource,Long recordId,Map<String,Object> body) {
        String table=table(resource);
        if(table.equals("task_assignee")) throw FieldworkException.bad("请使用任务分派动作");
        // Parent locks serialize sibling changes; all protected rows are read with
        // locking reads, so REPEATABLE READ cannot reuse a pre-lock snapshot.
        if(Set.of("subarea","org_member").contains(table)) {
            String parentKey=table.equals("subarea")?"work_area_id":"organization_id";
            Object parent=recordId==null?body.get(camel(parentKey)):raw(table,recordId).get(parentKey);
            var lockedParent=db.lock(table.equals("subarea")?"work_area":"organization",id(parent));
            if(lockedParent==null||lockedParent.get("deleted_at")!=null)throw new FieldworkException(404,"所属单位或区域不存在");
        }
        Map<String,Object> before=recordId==null?null:db.lock(table,recordId);
        if(recordId!=null) {
            if(before==null||before.get("deleted_at")!=null)throw new FieldworkException(404,"记录不存在或已删除");
            manage(actor,table,before);
        }
        Map<String,Object> values=new LinkedHashMap<>();
        Set<String> ignored=Set.of("boundaryVersion","confirmOverlap","workAreaIds");
        for(var entry:body.entrySet()) {
            if(ignored.contains(entry.getKey())) continue;
            String key=snake(entry.getKey());
            if(!FieldworkSql.COLUMNS.get(table).contains(key)||Set.of("deleted_at","created_by","current_plan_id","boundary_version").contains(key) || (table.equals("field_task")&&key.equals("status"))) throw FieldworkException.bad("不允许修改字段："+entry.getKey());
            Object value=entry.getValue();
            if(value instanceof String s) { value=s.trim(); if(s.length()>20000)throw FieldworkException.bad("字段过长"); if(s.isBlank())value=null; }
            if(key.endsWith("_id") && value!=null) value=id(value);
            if(Set.of("starts_at","ends_at","joined_at").contains(key)&&value!=null) value=time(value);
            if(key.equals("boundary")&&value!=null) { boundaries.geometry(value);value=encode(value); }
            values.put(key,value);
        }
        Map<String,Object> row=new LinkedHashMap<>();if(before!=null)row.putAll(before);row.putAll(values);
        if(before==null) defaults(table,row,values,actor);
        // 作业区中心点由边界自动推导，避免手工填写与边界不一致。
        if("work_area".equals(table)&&row.get("boundary")!=null) {
            double[] center=boundaries.center(row.get("boundary"));
            java.math.BigDecimal longitude=java.math.BigDecimal.valueOf(center[0]).setScale(7,java.math.RoundingMode.HALF_UP);
            java.math.BigDecimal latitude=java.math.BigDecimal.valueOf(center[1]).setScale(7,java.math.RoundingMode.HALF_UP);
            row.put("center_longitude",longitude); row.put("center_latitude",latitude);
            values.put("center_longitude",longitude); values.put("center_latitude",latitude);
        }
        validate(actor,table,row,before,body);
        if(before==null) {
            db.insert(table,values);recordId=id(values.get("id"));values.remove("id");row.put("id",recordId);
        } else if(!values.isEmpty()) db.update(table,recordId,values);
        if(table.equals("work_area")||table.equals("subarea")) {
            if(before!=null&&values.containsKey("boundary")) {
                int version=((Number)before.get("boundary_version")).intValue()+1;
                db.update(table,recordId,Map.of("boundary_version",version));row.put("boundary_version",version);
            }
        }
        if(table.equals("org_member")) {
            if("ACTIVE".equals(row.get("status"))) db.grantWorkerRole(id(row.get("user_id")),actor.id());
            db.bumpAuthVersion(id(row.get("user_id")));
        }
        if(table.equals("project")&&body.containsKey("workAreaIds")) setAreas(actor,recordId,body.get("workAreaIds"),row);
        audit(actor,table,recordId,before,row,before==null?"CREATE":"UPDATE","资料维护");
        return present(actor,table,raw(table,recordId));
    }
    void defaults(String table,Map<String,Object> row,Map<String,Object> values,Actor actor) {
        Map<String,Object> defaults=new HashMap<>();
        if(FieldworkSql.COLUMNS.get(table).contains("status")) defaults.put("status",Set.of("work_area","field_task").contains(table)?"DRAFT":"ACTIVE");
        if(table.equals("organization"))defaults.put("created_by",actor.id());
        if(table.equals("org_member"))defaults.put("joined_at",LocalDateTime.now());
        if(table.equals("field_task"))defaults.put("priority","NORMAL");
        if(table.equals("work_area")||table.equals("subarea"))defaults.put("boundary_version",1);
        defaults.forEach((k,v)->{if(!row.containsKey(k)){row.put(k,v);values.put(k,v);}});
    }
    void required(Map<String,Object> row,String fields) {
        for(String key:fields.split(" ")) if(row.get(key)==null||row.get(key).toString().isBlank()) throw FieldworkException.bad("缺少必填字段："+camel(key));
    }
    void validate(Actor actor,String table,Map<String,Object> row,Map<String,Object> before,Map<String,Object> body) {
        if(table.equals("organization")) {if(!actor.admin())throw new FieldworkException(403,"仅系统管理员可维护单位");required(row,"name status");}
        else { manage(actor,table,row); var organization=raw("organization",org(table,row)); if(!"ACTIVE".equals(organization.get("status")))throw FieldworkException.conflict("所属单位已停用"); }
        for(String key:List.of("name","task_no","code","admin_region")) if(row.get(key)!=null&&row.get(key).toString().length()> (key.equals("task_no")?48:key.equals("code")?40:160)) throw FieldworkException.bad("字段过长："+camel(key));
        if(row.get("status")!=null) {
            Set<String> allowed=switch(table) {case "organization","org_member","subarea"->Set.of("ACTIVE","DISABLED");case "project"->Set.of("ACTIVE","ARCHIVED");case "work_area"->Set.of("DRAFT","ACTIVE","DISABLED");default->Set.of("DRAFT","PENDING_ACCEPT","PENDING_START","RUNNING","PENDING_REVIEW","NEEDS_CORRECTION","COMPLETED","CANCELLED","ARCHIVED");};
            if(!allowed.contains(row.get("status").toString()))throw FieldworkException.bad("状态值无效");
        }
        if(before!=null)for(String key:List.of("organization_id","project_id","work_area_id","user_id")) if(body.containsKey(camel(key))&&!Objects.equals(String.valueOf(before.get(key)),String.valueOf(row.get(key))))throw FieldworkException.conflict("已创建记录不能变更所属单位、项目、作业区或成员账号");
        switch(table) {
            case "org_member" -> {
                db.lock("organization",id(row.get("organization_id")));
                required(row,"organization_id user_id duty status");requireUser(id(row.get("user_id")));
                // 只能添加尚未加入任何单位的用户，避免单位之间互相拉人。
                if(before==null&&db.count("org_member","user_id=#{args.user} AND status='ACTIVE'",Map.of("user",id(row.get("user_id"))))>0)
                    throw FieldworkException.conflict("该账号已加入其他单位，只能添加尚未加入任何单位的用户");
                if(!Set.of("MANAGER","WORKER").contains(row.get("duty")))throw FieldworkException.bad("成员职责无效");
                if("MANAGER".equals(row.get("duty"))&&!actor.admin()&&(before==null||!"MANAGER".equals(before.get("duty")))) throw new FieldworkException(403,"仅系统管理员可指定单位管理者；单位管理者只能添加作业人员");
                if("MANAGER".equals(row.get("duty"))&&"ACTIVE".equals(row.get("status"))&&db.count("org_member","user_id=#{args.user} AND duty='MANAGER' AND status='ACTIVE' AND organization_id<>#{args.org}",Map.of("user",row.get("user_id"),"org",row.get("organization_id")))>0) throw new FieldworkException(409,"该管理者已管理其他单位");
                if("MANAGER".equals(row.get("duty"))&&!db.roles(id(row.get("user_id"))).contains("ORG_MANAGER"))throw FieldworkException.bad("请先由账号管理员授予单位管理者角色");
                if("DISABLED".equals(row.get("status"))) {
                    long user=id(row.get("user_id")),organization=id(row.get("organization_id"));
                    if(db.count("task_assignee","user_id=#{args.uid} AND task_id IN (SELECT t.id FROM field_task t JOIN project p ON p.id=t.project_id WHERE p.organization_id=#{args.org} AND t.deleted_at IS NULL AND t.status NOT IN ('DRAFT','COMPLETED','CANCELLED','ARCHIVED'))",Map.of("uid",user,"org",organization))>0)throw FieldworkException.conflict("该成员存在未结束的正式任务，不能停用");
                    if(before!=null&&"MANAGER".equals(before.get("duty"))&&lastManager(organization,id(before.get("id"))))throw FieldworkException.conflict("不能停用单位最后一名管理者");
                }
                if(before!=null&&"MANAGER".equals(before.get("duty"))&&"ACTIVE".equals(before.get("status"))&&!"MANAGER".equals(row.get("duty"))&&lastManager(id(row.get("organization_id")),id(before.get("id"))))throw FieldworkException.conflict("不能降级单位最后一名管理者");
            }
            case "project" -> {required(row,"organization_id manager_id name status");member(id(row.get("organization_id")),id(row.get("manager_id")));}
            case "work_area" -> {
                required(row,"organization_id manager_id name habitat admin_region center_longitude center_latitude boundary status");
                member(id(row.get("organization_id")),id(row.get("manager_id")));
                number(row.get("center_longitude"),-180,180);number(row.get("center_latitude"),-90,90);
                boundaries.geometry(row.get("boundary"));
                boundaryVersion(before,body);
                if(before!=null&&body.containsKey("boundary"))for(var child:db.lockSubareas(id(row.get("id"))))boundaries.requireInside(row.get("boundary"),child.get("boundary"));
            }
            case "subarea" -> {
                required(row,"work_area_id manager_id code name boundary status");var area=db.lock("work_area",id(row.get("work_area_id")));
                if(area==null||area.get("deleted_at")!=null)throw new FieldworkException(404,"父作业区不存在");
                member(org(table,row),id(row.get("manager_id")));boundaries.requireInside(area.get("boundary"),row.get("boundary"));boundaryVersion(before,body);
                for(var other:db.lockSubareas(id(row.get("work_area_id")))) {
                    if(before!=null&&id(other.get("id"))==id(before.get("id")))continue;
                    if(boundaries.overlaps(row.get("boundary"),other.get("boundary"))&&!Boolean.TRUE.equals(body.get("confirmOverlap")))throw FieldworkException.conflict("分区存在重叠，核实后勾选确认重叠再保存");
                }
            }
            case "project_work_area" -> {required(row,"project_id work_area_id");if(org("work_area",raw("work_area",id(row.get("work_area_id"))))!=org(table,row))throw FieldworkException.bad("项目和作业区必须属于同一单位");}
            case "field_task" -> {
                required(row,"project_id work_area_id leader_id task_no name method priority starts_at ends_at objective");
                if(before!=null&&!"DRAFT".equals(before.get("status")))throw FieldworkException.conflict("仅草稿任务可编辑；请先重开任务");
                var project=raw("project",id(row.get("project_id")));var area=raw("work_area",id(row.get("work_area_id")));
                if(!"ACTIVE".equals(project.get("status"))||!"ACTIVE".equals(area.get("status")))throw FieldworkException.bad("项目与作业区必须有效");
                if(org("project",project)!=org("work_area",area))throw FieldworkException.bad("任务区域与项目必须属于同一单位");
                if(db.count("project_work_area","project_id=#{args.project} AND work_area_id=#{args.area}",Map.of("project",row.get("project_id"),"area",row.get("work_area_id")))==0)throw FieldworkException.bad("请先将作业区关联到项目");
                if(row.get("subarea_id")!=null) {var sub=raw("subarea",id(row.get("subarea_id")));if(id(sub.get("work_area_id"))!=id(row.get("work_area_id"))||!"ACTIVE".equals(sub.get("status")))throw FieldworkException.bad("任务分区不属于当前作业区或已停用");}
                managerMember(org(table,row),id(row.get("leader_id")));
                if(row.get("target_species_id")!=null&&db.species(id(row.get("target_species_id")))==null)throw FieldworkException.bad("目标物种不存在或未审核");
                if(!Set.of("GROUND","DRONE").contains(row.get("method"))||!Set.of("LOW","NORMAL","HIGH").contains(row.get("priority")))throw FieldworkException.bad("执行方式或优先级无效");
                if(!time(row.get("ends_at")).isAfter(time(row.get("starts_at"))))throw FieldworkException.bad("结束时间必须晚于开始时间");
            }
        }
    }
    void boundaryVersion(Map<String,Object> before,Map<String,Object> body) {
        if(before!=null&&body.containsKey("boundary")&&!Objects.equals(String.valueOf(body.get("boundaryVersion")),String.valueOf(before.get("boundary_version"))))throw FieldworkException.conflict("边界版本已变化，请刷新后重试");
    }
    void number(Object v,double min,double max) {try{double n=Double.parseDouble(v.toString());if(!Double.isFinite(n)||n<min||n>max)throw new Exception();}catch(Exception e){throw FieldworkException.bad("经纬度数值超出范围");}}
    void requireUser(long user) {var u=db.user(user);if(u==null||!"ACTIVE".equals(u.get("status")))throw FieldworkException.bad("用户不存在或已禁用");}
    public void member(long organization,long user) {
        requireUser(user);
        if(db.count("org_member","organization_id=#{args.org} AND user_id=#{args.user} AND status='ACTIVE'",Map.of("org",organization,"user",user))==0)throw FieldworkException.bad("人员必须是本单位有效成员");
    }
    public void managerMember(long organization,long user) {
        member(organization,user);
        if(db.count("org_member","organization_id=#{args.org} AND user_id=#{args.user} AND duty='MANAGER' AND status='ACTIVE'",Map.of("org",organization,"user",user))==0||!db.roles(user).contains("ORG_MANAGER"))throw FieldworkException.bad("任务负责人必须是本单位有效的单位管理者");
    }
    public void workerMember(long organization,long user) {
        member(organization,user);
        if(db.count("org_member","organization_id=#{args.org} AND user_id=#{args.user} AND duty='WORKER' AND status='ACTIVE'",Map.of("org",organization,"user",user))==0)throw FieldworkException.bad("执行人员必须是本单位有效的外业工作人员");
    }
    void setAreas(Actor actor,long project,Object ids,Map<String,Object> row) {
        if(!(ids instanceof List<?> list)||list.size()>100)throw FieldworkException.bad("workAreaIds须为最多100个编号的数组");
        Set<Long> desired=new HashSet<>();for(Object area:list){long n=id(area);var a=raw("work_area",n);if(org("work_area",a)!=org("project",row))throw FieldworkException.bad("关联区域与项目不同单位");desired.add(n);}
        List<Map<String,Object>> existing=db.select("project_work_area","project_id=#{args.id}",Map.of("id",project),10000,0);
        for(var link:existing)if(!desired.contains(id(link.get("work_area_id")))) {
            if(db.count("field_task","project_id=#{args.project} AND work_area_id=#{args.area}",Map.of("project",project,"area",link.get("work_area_id")))>0)throw FieldworkException.conflict("区域已有任务历史，不能移除项目关联");
            db.removeProjectArea(id(link.get("id")));
        }
        for(long area:desired)if(existing.stream().noneMatch(x->id(x.get("work_area_id"))==area))db.insert("project_work_area",new LinkedHashMap<>(Map.of("project_id",project,"work_area_id",area)));
        row.put("workAreaIds",desired);
    }
    public Map<String,Object> batchDelete(Actor actor,String resource,List<?> ids) {
        if(ids==null||ids.isEmpty()||ids.size()>100)throw FieldworkException.bad("请选择1至100条记录");
        int success=0;List<Map<String,Object>> failures=new ArrayList<>();
        for(Object value:new LinkedHashSet<>(ids))try {long key=id(value);transactions.executeWithoutResult(s->delete(actor,resource,key));success++;}
        catch(Exception ex){failures.add(Map.of("id",String.valueOf(value),"code",ex instanceof FieldworkException f?String.valueOf(f.status):"CONFLICT","message",ex instanceof FieldworkException?ex.getMessage():"有关联数据，删除失败"));}
        Map<String,Object> result=Map.of("successCount",success,"failures",failures);
        final int successes=success;
        transactions.executeWithoutResult(s->auditService.batch(actor.id(),actor.role(),table(resource).toUpperCase(Locale.ROOT),successes,failures.size(),result));
        return result;
    }
    @Transactional
    public void delete(Actor actor,String resource,long key) {
        String table=table(resource);var before=db.lock(table,key);if(before==null||before.get("deleted_at")!=null)throw new FieldworkException(404,"记录不存在或已删除");manage(actor,table,before);
        if(table.equals("org_member")) {
            var after=new LinkedHashMap<>(before);after.put("status","DISABLED");validate(actor,table,after,before,Map.of("status","DISABLED"));db.update(table,key,Map.of("status","DISABLED"));db.bumpAuthVersion(id(before.get("user_id")));audit(actor,table,key,before,after,"DISABLE_MEMBER","成员关系停用，历史保留");return;
        }
        if(table.equals("project_work_area")) {
            if(db.count("field_task","project_id=#{args.project} AND work_area_id=#{args.area}",Map.of("project",before.get("project_id"),"area",before.get("work_area_id")))>0)throw FieldworkException.conflict("项目与区域已有任务历史，不能解除关联");
            db.removeProjectArea(key);audit(actor,table,key,before,Map.of("removed",true),"UNLINK","解除未使用的项目区域关联");return;
        }
        if(!soft(table))throw FieldworkException.conflict("关系记录保留历史，请使用职责、状态或分派操作");
        if(table.equals("organization")&&(db.count("project","organization_id=#{args.id} AND deleted_at IS NULL",Map.of("id",key))>0||db.count("work_area","organization_id=#{args.id} AND deleted_at IS NULL",Map.of("id",key))>0||db.count("org_member","organization_id=#{args.id} AND status='ACTIVE'",Map.of("id",key))>0))throw FieldworkException.conflict("单位仍有关联成员、项目或作业区");
        if(table.equals("project")&&db.count("field_task","project_id=#{args.id} AND deleted_at IS NULL",Map.of("id",key))>0)throw FieldworkException.conflict("项目存在任务，请归档处理");
        if(table.equals("work_area")&&(db.count("subarea","work_area_id=#{args.id} AND deleted_at IS NULL",Map.of("id",key))>0||db.count("field_task","work_area_id=#{args.id} AND deleted_at IS NULL",Map.of("id",key))>0||db.count("project_work_area","work_area_id=#{args.id}",Map.of("id",key))>0))throw FieldworkException.conflict("作业区存在分区、项目或任务关联，请停用处理");
        if(table.equals("subarea")&&db.count("field_task","subarea_id=#{args.id} AND deleted_at IS NULL",Map.of("id",key))>0)throw FieldworkException.conflict("分区存在任务，请停用处理");
        if(table.equals("field_task")&&!Set.of("DRAFT","CANCELLED","COMPLETED","ARCHIVED").contains(before.get("status")))throw FieldworkException.conflict("进行中的任务不可删除，请按流程取消或归档");
        db.update(table,key,Map.of("deleted_at",LocalDateTime.now()));audit(actor,table,key,before,Map.of("deleted",true),"DELETE","逻辑删除，历史保留");
    }
    void audit(Actor a,String table,long key,Map<String,Object> before,Map<String,Object> after,String action,String reason) {
        Map<String,Object> h=new HashMap<>();h.put("type",table.toUpperCase(Locale.ROOT));h.put("id",key);h.put("actor",a.id());h.put("role",a.role());h.put("before",before==null?null:before.get("status"));h.put("after",after.get("status"));h.put("reason",reason);h.put("oldJson",before==null?null:encode(before));h.put("newJson",encode(after));db.history(h);
        auditService.success(a.id(),a.role(),action,table.toUpperCase(Locale.ROOT),key,Map.of("reason",reason));
    }
    public Map<String,Object> output(Map<String,Object> row) {
        Map<String,Object> result=new LinkedHashMap<>();
        row.forEach((k,v)->{Object value=v;if(value!=null){if(k.equals("id")||k.endsWith("_id"))value=value.toString();else if(k.equals("boundary")){try{value=json.readValue(value.toString(),Object.class);}catch(Exception ignored){}}else if(value instanceof Timestamp t)value=t.toLocalDateTime().atOffset(ZoneOffset.ofHours(8)).toString();else if(value instanceof LocalDateTime t)value=t.atOffset(ZoneOffset.ofHours(8)).toString();}result.put(camel(k),value);});
        return result;
    }
    boolean lastManager(long organization,long excluded) {return db.lockMembers(organization).stream().noneMatch(m->id(m.get("id"))!=excluded&&"MANAGER".equals(m.get("duty"))&&"ACTIVE".equals(m.get("status")));}
    Map<String,Object> present(Actor actor,String table,Map<String,Object> row) {
        var result=output(row);
        if(table.equals("work_area"))result.put("taskCount",db.areaTaskCount(id(row.get("id")),actor.id(),actor.canManage(org(table,row))));
        return result;
    }
    public String encode(Object v) {try{return v instanceof String s?s:json.writeValueAsString(v);}catch(Exception ex){throw FieldworkException.bad("JSON格式错误");}}
    static String snake(String s) {return s.replaceAll("([a-z0-9])([A-Z])","$1_$2").toLowerCase(Locale.ROOT);}
    static String camel(String s) {StringBuilder b=new StringBuilder();boolean upper=false;for(char c:s.toCharArray()){if(c=='_')upper=true;else{b.append(upper?Character.toUpperCase(c):c);upper=false;}}return b.toString();}
    static LocalDateTime time(Object value) {
        if(value instanceof Timestamp t)return t.toLocalDateTime();if(value instanceof LocalDateTime t)return t;
        try{return OffsetDateTime.parse(value.toString()).atZoneSameInstant(ZoneId.of("Asia/Shanghai")).toLocalDateTime();}catch(Exception ex){throw FieldworkException.bad("时间须为带时区的ISO8601格式");}
    }
}
