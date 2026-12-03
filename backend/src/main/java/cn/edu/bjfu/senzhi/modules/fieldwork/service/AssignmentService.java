package cn.edu.bjfu.senzhi.modules.fieldwork.service;

import cn.edu.bjfu.senzhi.modules.fieldwork.mapper.FieldworkMapper;
import cn.edu.bjfu.senzhi.common.notification.NotificationService;
import cn.edu.bjfu.senzhi.modules.fieldwork.service.FieldworkIdentity.Actor;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name="senzhi.fieldwork.enabled",havingValue="true")
public class AssignmentService {
    private final FieldworkService data;private final FieldworkMapper db;private final TaskService tasks;private final NotificationService notifications;
    public AssignmentService(FieldworkService data,FieldworkMapper db,TaskService tasks,NotificationService notifications){this.data=data;this.db=db;this.tasks=tasks;this.notifications=notifications;}
    @Transactional
    public void assign(Actor a,long taskId,List<?> userIds,String reason) {
        var t=tasks.task(taskId);data.manage(a,"field_task",t);TaskService.requireReason(reason);
        if(!Set.of("DRAFT","PENDING_ACCEPT").contains(t.get("status")))throw FieldworkException.conflict("当前状态不能重新分派；请先重开计划");
        if(userIds==null||userIds.isEmpty()||userIds.size()>50)throw FieldworkException.bad("请选择1至50名执行人员");
        Set<Long> wanted=new HashSet<>();for(var value:userIds){long uid=FieldworkService.id(value);data.member(data.org("field_task",t),uid);wanted.add(uid);}
        var old=db.select("task_assignee","task_id=#{args.id}",Map.of("id",taskId),1000,0);
        if(!"DRAFT".equals(t.get("status"))&&!old.stream().map(r->FieldworkService.id(r.get("user_id"))).collect(java.util.stream.Collectors.toSet()).equals(wanted))throw FieldworkException.conflict("变更已发布计划的执行人员前，须重开计划生成新快照");
        for(var row:old)if(!wanted.contains(FieldworkService.id(row.get("user_id"))))db.removeAssignment(FieldworkService.id(row.get("id")));
        for(long uid:wanted) {
            var found=old.stream().filter(r->FieldworkService.id(r.get("user_id"))==uid).findFirst();
            if(found.isEmpty())db.insert("task_assignee",new LinkedHashMap<>(Map.of("task_id",taskId,"user_id",uid,"accept_status","PENDING")));
            else {Map<String,Object> changes=new LinkedHashMap<>();changes.put("accept_status","PENDING");changes.put("responded_at",null);changes.put("reason",reason);db.update("task_assignee",FieldworkService.id(found.get().get("id")),changes);}
            notifications.send(uid,"TASK_ASSIGNED","FIELD_TASK",taskId,"任务分派已更新："+t.get("name"));
        }
        data.audit(a,"field_task",taskId,Map.of("assignees",old),Map.of("userIds",wanted),"ASSIGN",reason);
    }
    @Transactional
    public void respond(long taskId,boolean accept,String reason) { respond(tasks.actor(),taskId,accept,reason); }
    @Transactional
    public void respond(Actor a,long taskId,boolean accept,String reason) {
        var task=tasks.task(taskId);data.read(a,"field_task",task);
        if(!"PENDING_ACCEPT".equals(task.get("status")))throw FieldworkException.conflict("任务当前不是待接收状态");
        var rows=db.select("task_assignee","task_id=#{args.task} AND user_id=#{args.user}",Map.of("task",taskId,"user",a.id()),1,0);
        if(rows.isEmpty())throw new FieldworkException(403,"任务未分派给当前账号");
        var before=rows.get(0);if(!"PENDING".equals(before.get("accept_status")))throw FieldworkException.conflict("已处理此分派");
        if(!accept)TaskService.requireReason(reason);
        Map<String,Object> changes=new LinkedHashMap<>();changes.put("accept_status",accept?"ACCEPTED":"REJECTED");changes.put("responded_at",LocalDateTime.now());changes.put("reason",reason);
        db.update("task_assignee",FieldworkService.id(before.get("id")),changes);data.audit(a,"task_assignee",FieldworkService.id(before.get("id")),before,changes,accept?"ACCEPT":"REJECT",reason==null?"接收任务":reason);
        if(accept&&db.count("task_assignee","task_id=#{args.task} AND accept_status<>'ACCEPTED'",Map.of("task",taskId))==0){db.update("field_task",taskId,Map.of("status","PENDING_START"));data.audit(a,"field_task",taskId,task,Map.of("status","PENDING_START"),"ALL_ACCEPTED","所有执行人员已接收");}
        if(!accept)notifications.send(FieldworkService.id(task.get("leader_id")),"TASK_REJECTED","FIELD_TASK",taskId,"任务被拒收，请处理："+task.get("name"));
    }
}
