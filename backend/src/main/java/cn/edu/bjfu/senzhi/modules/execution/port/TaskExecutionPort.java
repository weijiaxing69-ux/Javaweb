package cn.edu.bjfu.senzhi.modules.execution.port;

import java.util.List;

/** Member 5 TaskService boundary for task execution and acceptance access. */
public interface TaskExecutionPort {
    /** Lock the task, confirm the actor may start it, and return trusted current-plan fields. */
    TaskExecutionContext lockTaskForStart(String taskId, long actorId);

    /** Transition PENDING_START to RUNNING through TaskService in the caller's transaction. */
    void transitionTaskToRunning(String taskId, String planId);

    /** Enforce authenticated task-scope access for reading execution data. */
    TaskExecutionContext requireCanReadExecution(String taskId, long actorId);

    /** Lock the task and enforce assignee, RUNNING state, and drone method before recording a flight. */
    TaskExecutionContext lockTaskForFlightRecording(String taskId, long actorId);

    /** Lock the task and enforce assignee/RUNNING state before writing GPS evidence. */
    TaskExecutionContext lockTaskForPositionRecording(String taskId, long actorId);

    /** Lock the task and enforce assignee/RUNNING state before applying for an exception. */
    TaskExecutionContext lockTaskForExceptionSubmission(String taskId, long actorId);

    /** Enforce manager/reviewer permission for an exception decision. */
    TaskExecutionContext requireCanReviewExceptions(String taskId, long actorId);

    /** Lock the task and enforce assignee + RUNNING state before submitting results. */
    TaskExecutionContext lockTaskForSubmission(String taskId, long actorId);

    /** Lock the task and enforce manager permission before pending-review or direct point acceptance. */
    TaskExecutionContext lockTaskForAcceptance(String taskId, long actorId);

    /** Run a task state transition through TaskService inside the caller's transaction. */
    void transitionTask(String taskId, String nextStatus, String reason);

    /** Task leader and assignees, used for submission/acceptance notifications. */
    List<Long> taskParticipantUserIds(String taskId);
}
