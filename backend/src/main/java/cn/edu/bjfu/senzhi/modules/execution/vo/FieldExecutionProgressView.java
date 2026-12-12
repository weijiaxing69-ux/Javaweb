package cn.edu.bjfu.senzhi.modules.execution.vo;

import java.util.List;

public record FieldExecutionProgressView(
        String taskId,
        String planId,
        String executionId,
        String taskStatus,
        int requiredSiteCount,
        int passedSiteCount,
        List<SiteProgressView> sites) {
}
