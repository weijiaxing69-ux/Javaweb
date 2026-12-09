package cn.edu.bjfu.senzhi.modules.execution.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.execution.service.ExecutionService;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Profile("local")
public class ExecutionController {
    private final ExecutionService service;

    public ExecutionController(ExecutionService service) {
        this.service = service;
    }

    @GetMapping("/api/execution/records/{table}")
    public ApiResponse<List<Map<String, Object>>> list(@PathVariable String table) {
        return ApiResponse.ok(service.list(table));
    }

    @GetMapping("/api/execution/records/{table}/{id}")
    public ApiResponse<Map<String, Object>> get(@PathVariable String table, @PathVariable long id) {
        return ApiResponse.ok(service.get(table, id));
    }

    @PostMapping("/api/execution/records/{table}")
    public ApiResponse<Map<String, Object>> create(@PathVariable String table,
                                                    @RequestBody Map<String, Object> data) {
        return ApiResponse.ok(service.create(table, data));
    }

    @PutMapping("/api/execution/records/{table}/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable String table, @PathVariable long id,
                                                    @RequestBody Map<String, Object> data) {
        return ApiResponse.ok(service.update(table, id, data));
    }

    @DeleteMapping("/api/execution/records/{table}/{id}")
    public ApiResponse<Map<String, Integer>> delete(@PathVariable String table, @PathVariable long id) {
        return ApiResponse.ok(Map.of("deleted", service.delete(table, id)));
    }

    @GetMapping("/api/execution/tasks/{taskId}/executions/{executionId}/observations")
    public ApiResponse<List<Map<String, Object>>> observations(@PathVariable long taskId,
                                                               @PathVariable long executionId) {
        return ApiResponse.ok(service.listObservations(taskId, executionId));
    }

    @PostMapping("/api/execution/tasks/{taskId}/executions/{executionId}/sites/{siteId}/observations")
    public ApiResponse<Map<String, Object>> saveObservation(@PathVariable long taskId,
                                                             @PathVariable long executionId,
                                                             @PathVariable long siteId,
                                                             @RequestBody Map<String, Object> data) {
        return ApiResponse.ok(service.saveObservation(taskId, executionId, siteId, null, data));
    }

    @PutMapping("/api/execution/tasks/{taskId}/executions/{executionId}/sites/{siteId}/observations/{observationId}")
    public ApiResponse<Map<String, Object>> updateObservation(@PathVariable long taskId,
                                                               @PathVariable long executionId,
                                                               @PathVariable long siteId,
                                                               @PathVariable long observationId,
                                                               @RequestBody Map<String, Object> data) {
        return ApiResponse.ok(service.saveObservation(taskId, executionId, siteId, observationId, data));
    }

    @PostMapping("/api/execution/tasks/{taskId}/observations/{observationId}/media")
    public ApiResponse<List<Map<String, Object>>> uploadObservationMedia(@PathVariable long taskId,
                                                                         @PathVariable long observationId,
                                                                         @RequestParam("files") MultipartFile[] files) {
        return ApiResponse.ok(service.uploadObservationMedia(taskId, observationId, files));
    }

    @GetMapping("/api/execution/tasks/{taskId}/flights/{flightId}/media")
    public ApiResponse<List<Map<String, Object>>> flightMedia(@PathVariable long taskId,
                                                               @PathVariable long flightId) {
        return ApiResponse.ok(service.listFlightMedia(taskId, flightId));
    }

    @PostMapping("/api/execution/tasks/{taskId}/flights/{flightId}/media")
    public ApiResponse<List<Map<String, Object>>> uploadFlightMedia(@PathVariable long taskId,
                                                                    @PathVariable long flightId,
                                                                    @RequestParam("files") MultipartFile[] files) {
        return ApiResponse.ok(service.uploadFlightMedia(taskId, flightId, files));
    }

    @GetMapping("/api/execution/media/{fileId}/content")
    public ResponseEntity<Resource> fileContent(@PathVariable long fileId) throws Exception {
        Map<String, Object> file = service.fileContent(fileId);
        String contentType = String.valueOf(file.get("mimeType"));
        String filename = String.valueOf(file.get("originalName"));
        ContentDisposition disposition = ContentDisposition.inline().filename(filename, StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource((java.nio.file.Path) file.get("path")));
    }
}
