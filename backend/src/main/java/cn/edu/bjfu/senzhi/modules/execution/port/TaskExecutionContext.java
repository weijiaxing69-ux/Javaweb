package cn.edu.bjfu.senzhi.modules.execution.port;

/** Trusted task fields needed when starting an execution or recording a flight. */
public record TaskExecutionContext(
        String taskId,
        String executionMethod,
        String taskStatus,
        String currentPlanId) {
}
