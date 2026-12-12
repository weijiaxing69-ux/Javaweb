package cn.edu.bjfu.senzhi.modules.fieldwork.controller;

import java.util.List;
import java.util.Map;
import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.AddMemberRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.BulkMemberStatusRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.CreateOrganizationRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.MemberStatusRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.SaveProjectRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.SaveWorkAreaRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.WorkAreaIdsRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.dto.WorkAreaStatusRequest;
import cn.edu.bjfu.senzhi.modules.fieldwork.service.FieldworkService;
import jakarta.validation.Valid;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

@RestController
@Profile("local & member6-demo")
@RequestMapping("/api/fieldwork")
public class FieldworkController {
    private final FieldworkService service;

    public FieldworkController(FieldworkService service) { this.service = service; }

    @GetMapping("/context")
    public ApiResponse<Map<String, Object>> context() { return ApiResponse.ok(service.context()); }

    @GetMapping("/demo-manager-identities")
    public ApiResponse<List<Map<String, Object>>> demoManagerIdentities() {
        return ApiResponse.ok(service.demoManagerIdentities());
    }

    @GetMapping("/organizations")
    public ApiResponse<List<Map<String, Object>>> organizations() { return ApiResponse.ok(service.organizations()); }

    @GetMapping("/organizations/manager-candidates")
    public ApiResponse<List<Map<String, Object>>> managerCandidates() { return ApiResponse.ok(service.managerCandidates()); }

    @PostMapping("/organizations")
    public ApiResponse<Map<String, Object>> createOrganization(@Valid @RequestBody CreateOrganizationRequest request) {
        return ApiResponse.ok(service.createOrganization(request));
    }

    @PostMapping("/organizations/{organizationId}/managers/{managerId}")
    public ApiResponse<Void> authorizeManager(@PathVariable long organizationId, @PathVariable long managerId) {
        service.authorizeManager(organizationId, managerId);
        return ApiResponse.ok(null);
    }

    @PatchMapping("/organizations/{organizationId}/status")
    public ApiResponse<Void> updateOrganizationStatus(@PathVariable long organizationId, @RequestBody Map<String, String> body) {
        service.updateOrganizationStatus(organizationId, body.get("status"));
        return ApiResponse.ok(null);
    }

    @GetMapping("/members")
    public ApiResponse<List<Map<String, Object>>> members() { return ApiResponse.ok(service.members()); }

    @GetMapping("/members/candidates")
    public ApiResponse<List<Map<String, Object>>> memberCandidates() { return ApiResponse.ok(service.memberCandidates()); }

    @PostMapping("/members")
    public ApiResponse<Void> addMember(@Valid @RequestBody AddMemberRequest request) {
        service.addMember(request);
        return ApiResponse.ok(null);
    }

    @PatchMapping("/members/{userId}/status")
    public ApiResponse<Void> updateMemberStatus(@PathVariable long userId, @Valid @RequestBody MemberStatusRequest request) {
        service.updateMemberStatus(userId, request);
        return ApiResponse.ok(null);
    }

    @PatchMapping("/members/bulk-status")
    public ApiResponse<Void> updateMemberStatuses(@Valid @RequestBody BulkMemberStatusRequest request) {
        service.updateMemberStatuses(request);
        return ApiResponse.ok(null);
    }

    @GetMapping("/projects")
    public ApiResponse<List<Map<String, Object>>> projects() { return ApiResponse.ok(service.projects()); }

    @GetMapping("/projects/{projectId}")
    public ApiResponse<Map<String, Object>> project(@PathVariable long projectId) {
        return ApiResponse.ok(service.project(projectId));
    }

    @GetMapping("/projects/options")
    public ApiResponse<Map<String, Object>> projectOptions() { return ApiResponse.ok(service.projectOptions()); }

    @PostMapping("/projects")
    public ApiResponse<Map<String, Object>> saveProject(@Valid @RequestBody SaveProjectRequest request) {
        return ApiResponse.ok(service.saveProject(request));
    }

    @DeleteMapping("/projects/{projectId}")
    public ApiResponse<Void> archiveProject(@PathVariable long projectId) {
        service.archiveProject(projectId);
        return ApiResponse.ok(null);
    }

    @GetMapping("/work-areas")
    public ApiResponse<Map<String, Object>> workAreas(@RequestParam(defaultValue = "1") int page,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       @RequestParam(defaultValue = "") String q) {
        return ApiResponse.ok(service.workAreas(page, pageSize, q));
    }

    @GetMapping("/work-areas/options")
    public ApiResponse<Map<String, Object>> workAreaOptions() {
        return ApiResponse.ok(service.workAreaOptions());
    }

    @GetMapping("/work-areas/{workAreaId}")
    public ApiResponse<Map<String, Object>> workArea(@PathVariable long workAreaId) {
        return ApiResponse.ok(service.workArea(workAreaId));
    }

    @GetMapping("/work-areas/{workAreaId}/versions")
    public ApiResponse<List<Map<String, Object>>> workAreaVersions(@PathVariable long workAreaId) {
        return ApiResponse.ok(service.workAreaVersions(workAreaId));
    }

    @PostMapping("/work-areas")
    public ApiResponse<Map<String, Object>> saveWorkArea(@Valid @RequestBody SaveWorkAreaRequest request) {
        return ApiResponse.ok(service.saveWorkArea(request));
    }

    @PatchMapping("/work-areas/{workAreaId}/status")
    public ApiResponse<Void> updateWorkAreaStatus(@PathVariable long workAreaId,
                                                   @Valid @RequestBody WorkAreaStatusRequest request) {
        service.updateWorkAreaStatus(workAreaId, request.status());
        return ApiResponse.ok(null);
    }

    @PatchMapping("/work-areas/bulk-status")
    public ApiResponse<Void> updateWorkAreaStatuses(@Valid @RequestBody WorkAreaIdsRequest request,
                                                    @RequestParam String status) {
        service.updateWorkAreaStatuses(request.workAreaIds(), status);
        return ApiResponse.ok(null);
    }

    @DeleteMapping("/work-areas")
    public ApiResponse<Void> deleteWorkAreas(@Valid @RequestBody WorkAreaIdsRequest request) {
        service.deleteWorkAreas(request.workAreaIds());
        return ApiResponse.ok(null);
    }
}
