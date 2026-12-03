package cn.edu.bjfu.senzhi.modules.execution.controller;

import java.util.List;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.execution.dto.CreateFlightRecordRequest;
import cn.edu.bjfu.senzhi.modules.execution.service.FieldExecutionService;
import cn.edu.bjfu.senzhi.modules.execution.service.FlightRecordService;
import cn.edu.bjfu.senzhi.modules.execution.vo.FieldExecutionView;
import cn.edu.bjfu.senzhi.modules.execution.vo.FlightRecordView;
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
    private final FlightRecordService flightRecordService;

    public TaskExecutionController(FieldExecutionService executionService,
                                   FlightRecordService flightRecordService) {
        this.executionService = executionService;
        this.flightRecordService = flightRecordService;
    }

    @PostMapping("/start")
    public ApiResponse<FieldExecutionView> start(@PathVariable String taskId) {
        return ApiResponse.ok(executionService.start(taskId));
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
