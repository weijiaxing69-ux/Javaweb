package cn.edu.bjfu.senzhi.modules.execution.controller;

import java.util.List;
import java.util.Map;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.execution.dto.AcceptanceRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.SubmitResultsRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.CreateFlightRecordRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.CreateFieldExceptionRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.RecordPositionRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.ReviewFieldExceptionRequest;
import cn.edu.bjfu.senzhi.modules.execution.service.FieldExecutionService;
import cn.edu.bjfu.senzhi.modules.execution.service.FieldExecutionWorkflowService;
import cn.edu.bjfu.senzhi.modules.execution.service.ExecutionMediaService;
import cn.edu.bjfu.senzhi.modules.execution.service.FlightRecordService;
import cn.edu.bjfu.senzhi.modules.execution.service.TaskSubmissionService;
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
import org.springframework.http.MediaType;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import java.io.IOException;
import java.nio.file.Files;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.multipart.MultipartFile;
import cn.edu.bjfu.senzhi.modules.recognition.storage.StoredMedia;

@RestController
@Profile("local")
@RequestMapping("/api/execution/tasks/{taskId}")
public class TaskExecutionController {
    private final FieldExecutionService executionService;
    private final FieldExecutionWorkflowService workflowService;
    private final FlightRecordService flightRecordService;
    private final TaskSubmissionService submissionService;
    private final ExecutionMediaService mediaService;

    public TaskExecutionController(FieldExecutionService executionService,
                                   FieldExecutionWorkflowService workflowService,
                                   FlightRecordService flightRecordService,
                                   TaskSubmissionService submissionService,
                                   ExecutionMediaService mediaService) {
        this.executionService = executionService;
        this.workflowService = workflowService;
        this.flightRecordService = flightRecordService;
        this.submissionService = submissionService;
        this.mediaService = mediaService;
    }

    // —— 成果提交与验收 ——

    @PostMapping("/submissions")
    public ApiResponse<Map<String, Object>> submitResults(@PathVariable String taskId,
                                                          @Valid @RequestBody(required = false) SubmitResultsRequest request) {
        return ApiResponse.ok(submissionService.submit(taskId, request == null ? null : request.summary()));
    }

    @GetMapping("/submissions")
    public ApiResponse<List<Map<String, Object>>> submissions(@PathVariable String taskId) {
        return ApiResponse.ok(submissionService.submissions(taskId));
    }

    @GetMapping("/acceptance")
    public ApiResponse<Map<String, Object>> acceptance(@PathVariable String taskId) {
        return ApiResponse.ok(submissionService.acceptance(taskId));
    }

    @PostMapping("/acceptance")
    public ApiResponse<Map<String, Object>> accept(@PathVariable String taskId,
                                                   @Valid @RequestBody AcceptanceRequest request) {
        return ApiResponse.ok(submissionService.accept(taskId, request.decision(), request.opinion()));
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

    @GetMapping("/media")
    public ApiResponse<List<Map<String, Object>>> taskMedia(@PathVariable String taskId) {
        return ApiResponse.ok(mediaService.taskMedia(taskId));
    }

    @PostMapping(value = "/sites/{siteId}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<List<Map<String, Object>>> uploadSiteMedia(@PathVariable String taskId,
                                                                  @PathVariable String siteId,
                                                                  @RequestPart("files") MultipartFile[] files) {
        return ApiResponse.ok(mediaService.uploadSiteMedia(taskId, siteId, files));
    }

    @GetMapping("/flights/{flightId}/media")
    public ApiResponse<List<Map<String, Object>>> flightMedia(@PathVariable String taskId,
                                                              @PathVariable String flightId) {
        return ApiResponse.ok(mediaService.flightMedia(taskId, flightId));
    }

    @PostMapping(value = "/flights/{flightId}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<List<Map<String, Object>>> uploadFlightMedia(@PathVariable String taskId,
                                                                    @PathVariable String flightId,
                                                                    @RequestPart("files") MultipartFile[] files) {
        return ApiResponse.ok(mediaService.uploadFlightMedia(taskId, flightId, files));
    }

    @PostMapping(value = "/submissions/{submissionId}/media", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<List<Map<String, Object>>> uploadSubmissionMedia(@PathVariable String taskId,
                                                                        @PathVariable String submissionId,
                                                                        @RequestPart("files") MultipartFile[] files) {
        return ApiResponse.ok(mediaService.uploadSubmissionMedia(taskId, submissionId, files));
    }

    @GetMapping("/media/{fileId}/content")
    public ResponseEntity<Resource> taskMediaContent(@PathVariable String taskId,
                                                     @PathVariable String fileId) throws IOException {
        StoredMedia media = mediaService.openTaskMedia(taskId, fileId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(media.mimeType()))
                .contentLength(Files.size(media.path()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(media.originalName()).build().toString())
                .body(new FileSystemResource(media.path()));
    }
}
