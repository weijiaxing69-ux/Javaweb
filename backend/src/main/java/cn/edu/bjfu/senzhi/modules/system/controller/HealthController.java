package cn.edu.bjfu.senzhi.modules.system.controller;
import java.util.Map;
import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
/**
 * 健康检查接口，前端首页用它判断后端是否启动。
 * 只表示进程存活，不代表数据库连接正常。
 */
@RestController
public class HealthController {
    @GetMapping("/api/health")
    public ApiResponse<Map<String, String>> health() {
        // Process liveness only; not a database or third-party service check.
        return ApiResponse.ok(Map.of("application", "senzhi-backend", "status", "UP", "scope", "process-only"));
    }
}
