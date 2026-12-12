package cn.edu.bjfu.senzhi.modules.execution.port;

/**
 * Supplies trusted task planning data for the map/editor. A production adapter must check the
 * current session and task scope before returning the task boundary.
 */
public interface TaskPlanningContextPort {
    TaskPlanningContext requireCanReadPlanningContext(String taskId);
}
