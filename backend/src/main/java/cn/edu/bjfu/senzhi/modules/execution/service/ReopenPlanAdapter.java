package cn.edu.bjfu.senzhi.modules.execution.service;
import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.execution.mapper.ReopenPlanMapper;
import cn.edu.bjfu.senzhi.modules.fieldwork.service.PlanDraftPort;
import java.util.*;
import org.springframework.transaction.annotation.*;
import org.springframework.web.context.request.*;

/** Execution owns every plan write; Fieldwork only invokes this port. */
public class ReopenPlanAdapter implements PlanDraftPort {
    private final ReopenPlanMapper plans;private final SessionIdentity identity;
    public ReopenPlanAdapter(ReopenPlanMapper plans,SessionIdentity identity){this.plans=plans;this.identity=identity;}
    @Override @Transactional(propagation=Propagation.MANDATORY)
    public void prepareDraftFromPublished(long taskId,long publishedPlanId,long actorId){
        var request=(ServletRequestAttributes)RequestContextHolder.currentRequestAttributes();var actor=identity.current(request.getRequest().getSession(false));
        if(actor.id()!=actorId)throw new ApiException(403,"计划操作身份不一致");
        var task=plans.task(taskId);if(task==null)throw new ApiException(404,"任务不存在");
        if(!Set.of("CANCELLED","PENDING_ACCEPT","PENDING_START","NEEDS_CORRECTION","COMPLETED").contains(task.get("status"))||!String.valueOf(publishedPlanId).equals(String.valueOf(task.get("current_plan_id"))))throw new ApiException(409,"当前任务状态或发布版本不允许重开");
        long org=((Number)task.get("organization_id")).longValue();if(!actor.admin()&&(!actor.roles().contains("ORG_MANAGER")||plans.manages(org,actorId)==0))throw new ApiException(403,"仅本单位管理者可重开计划");
        var old=plans.plan(publishedPlanId);
        if(old==null||((Number)old.get("task_id")).longValue()!=taskId||!"PUBLISHED".equals(old.get("status")))throw new ApiException(409,"原计划不是当前任务的已发布版本");
        if(plans.draft(taskId)!=null)throw new ApiException(409,"该任务已存在计划草稿，请先处理已有草稿");
        Map<String,Object> draft=new HashMap<>();draft.put("taskId",taskId);draft.put("version",plans.nextVersion(taskId));draft.put("area",old.get("area_snapshot"));draft.put("requirements",old.get("requirements"));draft.put("snapshot",old.get("task_snapshot"));
        plans.insertDraft(draft);plans.copySites(publishedPlanId,((Number)draft.get("id")).longValue());
    }
}
