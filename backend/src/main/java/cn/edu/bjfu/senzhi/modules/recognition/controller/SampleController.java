package cn.edu.bjfu.senzhi.modules.recognition.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.modules.recognition.dto.BatchIdsRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.CreateSampleRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.SampleQuery;
import cn.edu.bjfu.senzhi.modules.recognition.dto.UpdateSampleRequest;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUserProvider;
import cn.edu.bjfu.senzhi.modules.recognition.service.SampleService;
import cn.edu.bjfu.senzhi.modules.recognition.support.IdParser;
import cn.edu.bjfu.senzhi.modules.recognition.vo.BatchDeleteResult;
import cn.edu.bjfu.senzhi.modules.recognition.vo.SampleVO;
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
@RequestMapping("/api/recognition/samples")
public class SampleController {

    private final SampleService sampleService;
    private final CurrentUserProvider currentUserProvider;

    public SampleController(SampleService sampleService, CurrentUserProvider currentUserProvider) {
        this.sampleService = sampleService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public ApiResponse<PageResult<SampleVO>> list(SampleQuery query) {
        return ApiResponse.ok(sampleService.list(query, currentUserProvider.currentUser()));
    }

    @GetMapping("/{sampleId}")
    public ApiResponse<SampleVO> get(@PathVariable String sampleId) {
        return ApiResponse.ok(sampleService.get(
                IdParser.require(sampleId, "sampleId"), currentUserProvider.currentUser()));
    }

    @PostMapping
    public ApiResponse<SampleVO> create(@Valid @RequestBody CreateSampleRequest request) {
        return ApiResponse.ok(sampleService.create(request, currentUserProvider.currentUser()));
    }

    @PatchMapping("/{sampleId}")
    public ApiResponse<SampleVO> update(
            @PathVariable String sampleId,
            @RequestBody UpdateSampleRequest request) {
        return ApiResponse.ok(sampleService.update(
                IdParser.require(sampleId, "sampleId"), request, currentUserProvider.currentUser()));
    }

    @DeleteMapping("/{sampleId}")
    public ApiResponse<Void> delete(@PathVariable String sampleId) {
        sampleService.delete(IdParser.require(sampleId, "sampleId"), currentUserProvider.currentUser());
        return ApiResponse.ok(null);
    }

    @PostMapping("/batch-delete")
    public ApiResponse<BatchDeleteResult> batchDelete(@Valid @RequestBody BatchIdsRequest request) {
        return ApiResponse.ok(sampleService.batchDelete(request, currentUserProvider.currentUser()));
    }
}
