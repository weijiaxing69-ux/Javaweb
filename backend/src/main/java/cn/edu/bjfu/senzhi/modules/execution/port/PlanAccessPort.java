package cn.edu.bjfu.senzhi.modules.execution.port;

/**
 * Integration boundary for authenticated task access. A concrete adapter must obtain the actor
 * from the server-side session and ask the fieldwork module to enforce both task scope and whether
 * the task's current status permits draft edits. Implementations must never trust a user ID or role
 * supplied in the request body.
 */
public interface PlanAccessPort {
    void requireCanReadPlan(String taskId);

    void requireCanEditPlan(String taskId);
}
