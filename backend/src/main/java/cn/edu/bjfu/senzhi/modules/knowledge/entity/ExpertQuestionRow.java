package cn.edu.bjfu.senzhi.modules.knowledge.entity;

/**
 * 专家问题列表投影：在问题实体上补充提问人和受理专家的显示名。
 */
public class ExpertQuestionRow extends ExpertQuestion {
    /** 提问人显示名。 */
    private String askerName;
    /** 受理专家显示名；未分派时为空。 */
    private String assignedExpertName;

    public String getAskerName() { return askerName; }
    public void setAskerName(String askerName) { this.askerName = askerName; }
    public String getAssignedExpertName() { return assignedExpertName; }
    public void setAssignedExpertName(String assignedExpertName) { this.assignedExpertName = assignedExpertName; }
}
