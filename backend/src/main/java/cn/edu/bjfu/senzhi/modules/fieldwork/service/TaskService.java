package cn.edu.bjfu.senzhi.modules.fieldwork.service;

import cn.edu.bjfu.senzhi.modules.fieldwork.mapper.FieldworkMapper;
import cn.edu.bjfu.senzhi.common.notification.NotificationService;
import cn.edu.bjfu.senzhi.modules.fieldwork.service.FieldworkIdentity.Actor;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.*;

@Service
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class TaskService {
    private final FieldworkService data;
    private final FieldworkMapper db;
    private final FieldworkIdentity identity;
    private final ObjectProvider<PlanDraftPort> plans;
    private final NotificationService notifications;
    public TaskService(FieldworkService data,FieldworkMapper db,FieldworkIdentity identity,ObjectProvider<PlanDraftPort> plans,NotificationService notifications) {this.data=data;this.db=db;this.identity=identity;this.plans=plans;this.notifications=notifications;}
    Actor actor() {
        var request=(ServletRequestAttributes)RequestContextHolder.currentRequestAttributes();
        return identity.current(request.getRequest().getSession(false));
    }
    Map<String,Object> task(long id) {var t=db.lockTask(id);if(t==null||t.get("deleted_at")!=null)throw new FieldworkException(404,"任务不存在或已删除");return t;}
    public Map<String,Object> getPlanningContext(long taskId) {return getPlanningContext(actor(),taskId);}
    public Map<String,Object> getPlanningContext(Actor a,long taskId) {
        var task=data.raw("field_task",taskId);data.read(a,"field_task",task);
        var area=data.raw("work_area",FieldworkService.id(task.get("work_area_id")));
        var project=data.raw("project",FieldworkService.id(task.get("project_id")));
        Map<String,Object> result=new LinkedHashMap<>();result.put("task",data.output(task));result.put("organizationId",String.valueOf(data.org("field_task",task)));result.put("project",data.output(project));result.put("workArea",data.output(area));
        result.put("subarea",task.get("subarea_id")==null?null:data.output(data.raw("subarea",FieldworkService.id(task.get("subarea_id")))));
        // 执行人员补充账号与姓名，前端不再只显示用户编号。
        var assigneeRows=db.select("task_assignee","task_id=#{args.id}",Map.of("id",taskId),10000,0);
        List<Long> assigneeIds=assigneeRows.stream().map(row->FieldworkService.id(row.get("user_id"))).distinct().toList();
        Map<Long,Map<String,Object>> assigneeUsers=new HashMap<>();
        if(!assigneeIds.isEmpty())for(var user:db.usersByIds(assigneeIds))assigneeUsers.put(FieldworkService.id(user.get("id")),user);
        List<Map<String,Object>> assignees=new ArrayList<>();
        for(var row:assigneeRows){var item=data.output(row);var user=assigneeUsers.get(FieldworkService.id(row.get("user_id")));if(user!=null){item.put("userName",user.get("display_name"));item.put("username",user.get("username"));}assignees.add(item);}
        result.put("assignees",assignees);result.put("coordinateSystem","WGS84");var draft=db.draftSummary(taskId);result.put("draftPlan",draft==null?null:data.output(draft));
        return result;
    }
    @Transactional
    public void bindPublishedPlan(long taskId,long planId) {
        Actor a=actor();var t=task(taskId);data.manage(a,"field_task",t);
        if(!"DRAFT".equals(t.get("status")))throw FieldworkException.conflict("只有草稿任务可以绑定发布计划");
        if(db.publishedPlan(taskId,planId)==null)throw FieldworkException.conflict("计划不是此任务的已发布版本");
        long org=data.org("field_task",t);var assignees=db.select("task_assignee","task_id=#{args.id}",Map.of("id",taskId),10000,0);
        if(assignees.isEmpty())throw FieldworkException.bad("发布前必须分派至少一名执行人员");
        for(var assigned:assignees)data.workerMember(org,FieldworkService.id(assigned.get("user_id")));
        var before=new LinkedHashMap<>(t);db.update("field_task",taskId,Map.of("current_plan_id",planId,"status","PENDING_ACCEPT"));t.put("current_plan_id",planId);t.put("status","PENDING_ACCEPT");
        for(var assigned:assignees) {db.update("task_assignee",FieldworkService.id(assigned.get("id")),new LinkedHashMap<>(Map.of("accept_status","PENDING")));notifications.send(FieldworkService.id(assigned.get("user_id")),"TASK_PUBLISHED","FIELD_TASK",taskId,"调查任务已发布，请接收："+t.get("name"));}
        data.audit(a,"field_task",taskId,before,t,"PLAN_PUBLISHED","绑定已发布计划");
    }
    @Transactional
    public void transition(long taskId,String next,String reason) {
        Actor a=actor();var t=task(taskId);data.read(a,"field_task",t);
        String state=t.get("status").toString();
        Map<String,Set<String>> graph=Map.of("PENDING_START",Set.of("RUNNING"),"RUNNING",Set.of("PENDING_REVIEW","COMPLETED"),"NEEDS_CORRECTION",Set.of("PENDING_REVIEW"),"PENDING_REVIEW",Set.of("COMPLETED","NEEDS_CORRECTION"));
        if(!graph.getOrDefault(state,Set.of()).contains(next))throw FieldworkException.conflict("非法任务状态变化："+state+" → "+next);
        if(state.equals("PENDING_REVIEW")||(state.equals("RUNNING")&&next.equals("COMPLETED")))data.manage(a,"field_task",t);
        else if(!a.admin()&&db.count("task_assignee","task_id=#{args.task} AND user_id=#{args.user} AND accept_status='ACCEPTED'",Map.of("task",taskId,"user",a.id()))==0)throw new FieldworkException(403,"只有已接收的执行人员可操作");
        if(reason==null||reason.isBlank())throw FieldworkException.bad("请填写状态变化原因");
        var before=new LinkedHashMap<>(t);db.update("field_task",taskId,Map.of("status",next));t.put("status",next);data.audit(a,"field_task",taskId,before,t,"TRANSITION",reason);
    }
    @Transactional
    public void cancel(Actor a,long taskId,String reason) {
        var t=task(taskId);data.manage(a,"field_task",t);
        if(!Set.of("DRAFT","PENDING_ACCEPT","PENDING_START").contains(t.get("status")))throw FieldworkException.conflict("只能取消尚未执行的任务");
        requireReason(reason);var before=new LinkedHashMap<>(t);db.update("field_task",taskId,Map.of("status","CANCELLED"));t.put("status","CANCELLED");data.audit(a,"field_task",taskId,before,t,"CANCEL",reason);
        for(var assigned:db.select("task_assignee","task_id=#{args.id}",Map.of("id",taskId),10000,0))notifications.send(FieldworkService.id(assigned.get("user_id")),"TASK_CANCELLED","FIELD_TASK",taskId,"任务已取消："+t.get("name"));
    }
    @Transactional
    public void reopen(Actor a,long taskId,String reason) {
        var t=task(taskId);data.manage(a,"field_task",t);requireReason(reason);
        if(!Set.of("CANCELLED","PENDING_ACCEPT","PENDING_START","NEEDS_CORRECTION","COMPLETED").contains(t.get("status")))throw FieldworkException.conflict("当前状态不允许重开计划");
        if(t.get("current_plan_id")!=null) {
            var port=plans.getIfAvailable();if(port==null)throw FieldworkException.conflict("成员6计划服务尚未接入，不能生成新计划草稿；原任务保持不变");
            port.prepareDraftFromPublished(taskId,FieldworkService.id(t.get("current_plan_id")),a.id());
        }
        var before=new LinkedHashMap<>(t);db.update("field_task",taskId,Map.of("status","DRAFT"));t.put("status","DRAFT");data.audit(a,"field_task",taskId,before,t,"REOPEN",reason);
    }
    static void requireReason(String reason) {if(reason==null||reason.isBlank()||reason.length()>2000)throw FieldworkException.bad("请填写1至2000字原因");}
}
