package cn.edu.bjfu.senzhi.modules.recognition.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.modules.recognition.dto.BatchIdsRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.CreateObservationRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.ObservationQuery;
import cn.edu.bjfu.senzhi.modules.recognition.dto.UpdateObservationRequest;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUserProvider;
import cn.edu.bjfu.senzhi.modules.recognition.service.ObservationService;
import cn.edu.bjfu.senzhi.modules.recognition.support.IdParser;
import cn.edu.bjfu.senzhi.modules.recognition.vo.BatchDeleteResult;
import cn.edu.bjfu.senzhi.modules.recognition.vo.ObservationVO;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnProperty(prefix = "senzhi.recognition", name = "enabled", havingValue = "true")
@RequestMapping("/api/recognition/observations")
public class ObservationController {

    private final ObservationService observationService;
    private final CurrentUserProvider currentUserProvider;

    public ObservationController(
            ObservationService observationService,
            CurrentUserProvider currentUserProvider) {
        this.observationService = observationService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public ApiResponse<PageResult<ObservationVO>> list(ObservationQuery query) {
        return ApiResponse.ok(observationService.list(query, currentUserProvider.currentUser()));
    }

    @GetMapping("/{observationId}")
    public ApiResponse<ObservationVO> get(@PathVariable String observationId) {
        return ApiResponse.ok(observationService.get(
                IdParser.require(observationId, "observationId"), currentUserProvider.currentUser()));
    }

    @PostMapping
    public ApiResponse<ObservationVO> create(@RequestBody CreateObservationRequest request) {
        return ApiResponse.ok(observationService.create(request, currentUserProvider.currentUser()));
    }

    @PatchMapping("/{observationId}")
    public ApiResponse<ObservationVO> update(
            @PathVariable String observationId,
            @RequestBody UpdateObservationRequest request) {
        return ApiResponse.ok(observationService.update(
                IdParser.require(observationId, "observationId"), request, currentUserProvider.currentUser()));
    }

    @PostMapping("/{observationId}/submit")
    public ApiResponse<ObservationVO> submit(@PathVariable String observationId) {
        return ApiResponse.ok(observationService.submit(
                IdParser.require(observationId, "observationId"), currentUserProvider.currentUser()));
    }

    @DeleteMapping("/{observationId}")
    public ApiResponse<Void> delete(@PathVariable String observationId) {
        observationService.delete(
                IdParser.require(observationId, "observationId"), currentUserProvider.currentUser());
        return ApiResponse.ok(null);
    }

    @PostMapping("/batch-delete")
    public ApiResponse<BatchDeleteResult> batchDelete(@Valid @RequestBody BatchIdsRequest request) {
        return ApiResponse.ok(observationService.batchDelete(request, currentUserProvider.currentUser()));
    }
}
