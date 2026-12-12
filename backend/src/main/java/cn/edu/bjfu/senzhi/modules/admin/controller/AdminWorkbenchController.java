package cn.edu.bjfu.senzhi.modules.admin.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.security.RequireRole;
import cn.edu.bjfu.senzhi.modules.admin.service.AdminOverviewService;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** 系统管理工作台：概览统计、筛选选项、导出与操作日志，仅管理员可用。 */
@RestController
@RequestMapping("/api/admin")
@RequireRole({"SUPER_ADMIN", "SYSTEM_ADMIN"})
public class AdminWorkbenchController {

    private final AdminOverviewService service;

    public AdminWorkbenchController(AdminOverviewService service) {
        this.service = service;
    }

    @GetMapping("/overview")
    public Object overview(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Long workAreaId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        return ApiResponse.ok(service.overview(category, organizationId, workAreaId, from, to));
    }

    @GetMapping("/options")
    public Object options() {
        return ApiResponse.ok(service.options());
    }

    @GetMapping("/logs")
    public Object logs(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize) {
        return ApiResponse.ok(service.logs(page, pageSize));
    }

    /** CSV 导出：带 BOM，Excel 直接打开不乱码。 */
    @GetMapping("/export")
    public ResponseEntity<byte[]> export(
            @RequestParam String type,
            @RequestParam(required = false) Long organizationId,
            @RequestParam(required = false) Long workAreaId,
            @RequestParam(required = false) String from,
            @RequestParam(required = false) String to) {
        Map<String, String> file = service.export(type, organizationId, workAreaId, from, to);
        byte[] body = ("﻿" + file.get("content")).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + file.get("fileName") + "\"")
                .body(body);
    }
}
