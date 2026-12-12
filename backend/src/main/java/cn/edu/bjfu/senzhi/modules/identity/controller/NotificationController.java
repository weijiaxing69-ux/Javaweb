package cn.edu.bjfu.senzhi.modules.identity.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.notification.NotificationService;
import cn.edu.bjfu.senzhi.common.security.IdentitySessionSupport;
import cn.edu.bjfu.senzhi.common.security.LoginUserSupport;
import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

/**
 * 站内通知：顶部通知铃铛调用。
 * 只返回当前登录账号自己的通知，标记已读前校验 CSRF。
 */
@RestController
@RequestMapping("/api/identity/notifications")
@ConditionalOnProperty(name = "senzhi.fieldwork.enabled", havingValue = "true")
public class NotificationController {

    private final NotificationService notifications;
    private final LoginUserSupport users;
    private final IdentitySessionSupport sessions;

    public NotificationController(
            NotificationService notifications,
            LoginUserSupport users,
            IdentitySessionSupport sessions) {
        this.notifications = notifications;
        this.users = users;
        this.sessions = sessions;
    }

    @GetMapping
    public Object list(
            @RequestParam(defaultValue = "false") boolean unread,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int pageSize,
            HttpServletRequest request) {
        User user = users.requireLogin(request);
        return ApiResponse.ok(notifications.list(user.getId(), unread, page, pageSize));
    }

    /** 全部标为已读，返回本次处理条数。 */
    @PostMapping("/read-all")
    public Object readAll(HttpServletRequest request) {
        User user = users.requireLogin(request);
        sessions.requireCsrf(request);
        return ApiResponse.ok(notifications.readAll(user.getId()));
    }

    @PostMapping("/{id:[0-9]+}/read")
    public Object read(@PathVariable long id, HttpServletRequest request) {
        User user = users.requireLogin(request);
        sessions.requireCsrf(request);
        notifications.read(user.getId(), id);
        return ApiResponse.ok(null);
    }
}
