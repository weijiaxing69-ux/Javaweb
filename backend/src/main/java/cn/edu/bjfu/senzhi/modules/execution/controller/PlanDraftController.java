package cn.edu.bjfu.senzhi.modules.execution.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.execution.dto.PublishPlanRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.SavePlanDraftRequest;
import cn.edu.bjfu.senzhi.modules.execution.service.PlanDraftService;
import cn.edu.bjfu.senzhi.modules.execution.service.PlanContextService;
import cn.edu.bjfu.senzhi.modules.execution.service.PlanPublicationService;
import cn.edu.bjfu.senzhi.modules.execution.vo.PlanDraftView;
import cn.edu.bjfu.senzhi.modules.execution.vo.PlanContextView;
import cn.edu.bjfu.senzhi.modules.execution.vo.PlanVersionView;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("local")
@RequestMapping("/api/execution/tasks/{taskId}")
public class PlanDraftController {
    private final PlanDraftService service;
    private final PlanPublicationService publicationService;
    private final PlanContextService contextService;

    public PlanDraftController(PlanDraftService service, PlanPublicationService publicationService,
                               PlanContextService contextService) {
        this.service = service;
        this.publicationService = publicationService;
        this.contextService = contextService;
    }

    @GetMapping("/context")
    public ApiResponse<PlanContextView> getContext(@PathVariable String taskId) {
        return ApiResponse.ok(contextService.get(taskId));
    }

    @GetMapping("/plan")
    public ApiResponse<PlanDraftView> getDraft(@PathVariable String taskId) {
        return ApiResponse.ok(service.getDraft(taskId));
    }

    @PutMapping("/plan")
    public ApiResponse<PlanDraftView> saveDraft(@PathVariable String taskId,
                                                @Valid @RequestBody SavePlanDraftRequest request) {
        return ApiResponse.ok(service.saveDraft(taskId, request));
    }

    @PostMapping("/plan/publish")
    public ApiResponse<PlanVersionView> publish(@PathVariable String taskId,
                                                @Valid @RequestBody PublishPlanRequest request) {
        return ApiResponse.ok(publicationService.publish(taskId, request));
    }

    @GetMapping("/plan-versions/{planId}")
    public ApiResponse<PlanVersionView> getPublishedVersion(@PathVariable String taskId,
                                                            @PathVariable String planId) {
        return ApiResponse.ok(service.getPublishedVersion(taskId, planId));
    }

    @GetMapping("/plan-versions")
    public ApiResponse<List<PlanVersionView>> getPublishedVersions(@PathVariable String taskId) {
        return ApiResponse.ok(service.getPublishedVersions(taskId));
    }
}
