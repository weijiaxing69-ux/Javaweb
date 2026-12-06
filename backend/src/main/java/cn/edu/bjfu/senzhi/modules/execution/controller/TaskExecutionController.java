package cn.edu.bjfu.senzhi.modules.execution.controller;

import java.util.List;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.execution.dto.CreateFlightRecordRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.CreateFieldExceptionRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.RecordPositionRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.ReviewFieldExceptionRequest;
import cn.edu.bjfu.senzhi.modules.execution.service.FieldExecutionService;
import cn.edu.bjfu.senzhi.modules.execution.service.FieldExecutionWorkflowService;
import cn.edu.bjfu.senzhi.modules.execution.service.FlightRecordService;
import cn.edu.bjfu.senzhi.modules.execution.vo.FieldExceptionView;
import cn.edu.bjfu.senzhi.modules.execution.vo.FieldExecutionProgressView;
import cn.edu.bjfu.senzhi.modules.execution.vo.FieldExecutionView;
import cn.edu.bjfu.senzhi.modules.execution.vo.FlightRecordView;
import cn.edu.bjfu.senzhi.modules.execution.vo.PositionCheckView;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("local")
@RequestMapping("/api/execution/tasks/{taskId}")
public class TaskExecutionController {
    private final FieldExecutionService executionService;
    private final FieldExecutionWorkflowService workflowService;
    private final FlightRecordService flightRecordService;

    public TaskExecutionController(FieldExecutionService executionService,
                                   FieldExecutionWorkflowService workflowService,
                                   FlightRecordService flightRecordService) {
        this.executionService = executionService;
        this.workflowService = workflowService;
        this.flightRecordService = flightRecordService;
    }

    @PostMapping("/start")
    public ApiResponse<FieldExecutionView> start(@PathVariable String taskId) {
        return ApiResponse.ok(executionService.start(taskId));
    }

    @GetMapping("/progress")
    public ApiResponse<FieldExecutionProgressView> progress(@PathVariable String taskId) {
        return ApiResponse.ok(workflowService.getProgress(taskId));
    }

    @PostMapping("/positions")
    public ApiResponse<PositionCheckView> recordPosition(@PathVariable String taskId,
                                                         @Valid @RequestBody RecordPositionRequest request) {
        return ApiResponse.ok(workflowService.recordPosition(taskId, request));
    }

    @GetMapping("/exceptions")
    public ApiResponse<List<FieldExceptionView>> exceptions(@PathVariable String taskId) {
        return ApiResponse.ok(workflowService.listExceptions(taskId));
    }

    @PostMapping("/exceptions")
    public ApiResponse<FieldExceptionView> applyException(@PathVariable String taskId,
                                                          @Valid @RequestBody CreateFieldExceptionRequest request) {
        return ApiResponse.ok(workflowService.applyException(taskId, request));
    }

    @PostMapping("/exceptions/{exceptionId}/review")
    public ApiResponse<FieldExceptionView> reviewException(@PathVariable String taskId,
                                                           @PathVariable String exceptionId,
                                                           @Valid @RequestBody ReviewFieldExceptionRequest request) {
        return ApiResponse.ok(workflowService.reviewException(taskId, exceptionId, request));
    }

    @GetMapping("/flights")
    public ApiResponse<List<FlightRecordView>> getFlights(@PathVariable String taskId) {
        return ApiResponse.ok(flightRecordService.list(taskId));
    }

    @PostMapping("/flights")
    public ApiResponse<FlightRecordView> createFlight(@PathVariable String taskId,
                                                      @Valid @RequestBody CreateFlightRecordRequest request) {
        return ApiResponse.ok(flightRecordService.create(taskId, request));
    }
}
