package cn.edu.bjfu.senzhi.modules.execution.vo;

import java.time.OffsetDateTime;
import java.util.List;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanStatus;
import com.fasterxml.jackson.databind.JsonNode;

public record PlanVersionView(
        String taskId,
        String planId,
        Integer versionNo,
        Integer lockVersion,
        PlanStatus status,
        JsonNode areaSnapshot,
        JsonNode requirements,
        JsonNode taskSnapshot,
        List<PlanSiteView> sites,
        String publishedBy,
        OffsetDateTime publishedAt) {
}
