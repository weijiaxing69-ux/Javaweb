package cn.edu.bjfu.senzhi.modules.fieldwork.service;

/** Member 6 implements this port; called inside the same REQUIRED transaction. */
public interface PlanDraftPort {
    void prepareDraftFromPublished(long taskId,long publishedPlanId,long actorId);
}
