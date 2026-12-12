package cn.edu.bjfu.senzhi.modules.execution.port;

/**
 * Fieldwork integration boundary for publishing a plan. The implementation must lock the task
 * before returning its trusted context. Binding the published plan and task status must join the
 * caller's Spring transaction. It must delegate to TaskService rather than update field_task through
 * a mapper.
 */
public interface PlanPublicationPort {
    TaskPlanningContext lockTaskForPlanPublication(String taskId);

    void bindPublishedPlan(String taskId, String planId);
}
