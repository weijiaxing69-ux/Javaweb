package cn.edu.bjfu.senzhi.modules.execution.service;

import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskPlanningContext;
import cn.edu.bjfu.senzhi.modules.execution.port.TaskPlanningContextPort;
import cn.edu.bjfu.senzhi.modules.execution.vo.PlanContextView;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

@Service
@Profile("local")
public class PlanContextService {
    private final ObjectProvider<TaskPlanningContextPort> contextPortProvider;

    public PlanContextService(ObjectProvider<TaskPlanningContextPort> contextPortProvider) {
        this.contextPortProvider = contextPortProvider;
    }

    public PlanContextView get(String taskId) {
        TaskPlanningContextPort port = contextPortProvider.getIfAvailable();
        if (port == null) throw PlanDraftException.integrationRequired();
        TaskPlanningContext context = port.requireCanReadPlanningContext(taskId);
        if (context == null || !taskId.equals(context.taskId())) {
            throw PlanDraftException.integrationRequired();
        }
        return new PlanContextView(context.taskId(), context.taskNo(), context.executionMethod(),
                context.startsAt(), context.endsAt(), context.boundary(), context.boundaryVersion(), context.taskStatus(),
                context.currentPlanId());
    }
}
