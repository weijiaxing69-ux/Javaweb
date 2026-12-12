package cn.edu.bjfu.senzhi.modules.community.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.community.service.CommunityIdentity;
import cn.edu.bjfu.senzhi.modules.community.service.CommunityService;
import jakarta.servlet.http.*;
import java.util.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

/** 社区与专家服务控制器。写操作均校验 CSRF。 */
@RestController
@RequestMapping("/api/community")
@ConditionalOnProperty(name="senzhi.community.enabled", havingValue="true")
public class CommunityController {

    private final CommunityService data;
    private final CommunityIdentity identity;

    public CommunityController(CommunityService data, CommunityIdentity identity) { this.data = data; this.identity = identity; }

    @GetMapping("/status") public Object status() { return ApiResponse.ok(data.readiness()); }

    // —— 内容治理：敏感词库刷新（管理员，重建 AC 自动机） ——
    @PostMapping("/sensitive-words/reload") public Object reloadSensitiveWords(HttpServletRequest req) { identity.csrf(req); data.reloadSensitiveWords(identity.current(req.getSession(false))); return ApiResponse.ok(Map.of("reloaded", true)); }

    // —— 帖子 ——
    @GetMapping("/posts") public Object posts(@RequestParam Map<String,String> query, HttpServletRequest req) { return ApiResponse.ok(data.listPosts(identity.reader(req.getSession(false)), query)); }
    @GetMapping("/posts/{id:[0-9]+}") public Object post(@PathVariable long id, HttpServletRequest req) { return ApiResponse.ok(data.presentPost(identity.reader(req.getSession(false)), id)); }
    @PostMapping("/posts") public Object createPost(@RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.createPost(identity.current(req.getSession(false)), body)); }
    @PatchMapping("/posts/{id:[0-9]+}") public Object updatePost(@PathVariable long id, @RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.updatePost(identity.current(req.getSession(false)), id, body)); }
    @PostMapping("/posts/{id:[0-9]+}/submit") public Object submitPost(@PathVariable long id, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.submitPost(identity.current(req.getSession(false)), id)); }
    @DeleteMapping("/posts/{id:[0-9]+}") public Object deletePost(@PathVariable long id, HttpServletRequest req) { identity.csrf(req); data.delete(identity.current(req.getSession(false)), "posts", id); return ApiResponse.ok(null); }

    // —— 评论 ——
    @GetMapping("/posts/{id:[0-9]+}/comments") public Object comments(@PathVariable long id, @RequestParam Map<String,String> query, HttpServletRequest req) { return ApiResponse.ok(data.listComments(identity.reader(req.getSession(false)), id, query)); }
    @PostMapping("/posts/{id:[0-9]+}/comments") public Object createComment(@PathVariable long id, @RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.createComment(identity.current(req.getSession(false)), id, body)); }
    @DeleteMapping("/comments/{id:[0-9]+}") public Object deleteComment(@PathVariable long id, HttpServletRequest req) { identity.csrf(req); data.delete(identity.current(req.getSession(false)), "comments", id); return ApiResponse.ok(null); }

    // —— 点赞 ——
    @PutMapping("/posts/{id:[0-9]+}/like") public Object like(@PathVariable long id, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.like(identity.current(req.getSession(false)), id, true)); }
    @DeleteMapping("/posts/{id:[0-9]+}/like") public Object unlike(@PathVariable long id, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.like(identity.current(req.getSession(false)), id, false)); }

    // —— 举报 ——
    @GetMapping("/reports") public Object reports(@RequestParam Map<String,String> query, HttpServletRequest req) { return ApiResponse.ok(data.list(identity.current(req.getSession(false)), "reports", query)); }
    @GetMapping("/reports/{id:[0-9]+}") public Object report(@PathVariable long id, HttpServletRequest req) { return ApiResponse.ok(data.detail(identity.current(req.getSession(false)), "reports", id)); }
    @PostMapping("/reports") public Object createReport(@RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.createReport(identity.current(req.getSession(false)), body)); }
    @PostMapping("/reports/{id:[0-9]+}/resolve") public Object resolveReport(@PathVariable long id, @RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.resolveReport(identity.current(req.getSession(false)), id, body)); }

    // —— 内容审核 ——
    @GetMapping("/content-reviews") public Object contentReviews(@RequestParam Map<String,String> query, HttpServletRequest req) { return ApiResponse.ok(data.list(identity.current(req.getSession(false)), "content-reviews", query)); }
    // 待审核帖子版本列表：放在 {id} 之前，避免被数字路径匹配吞掉。
    @GetMapping("/content-reviews/pending") public Object pendingReviews(HttpServletRequest req) { return ApiResponse.ok(data.pendingRevisions(identity.current(req.getSession(false)))); }
    @GetMapping("/content-reviews/{id:[0-9]+}") public Object contentReview(@PathVariable long id, HttpServletRequest req) { return ApiResponse.ok(data.detail(identity.current(req.getSession(false)), "content-reviews", id)); }
    @PostMapping("/content-reviews") public Object decide(@RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.decide(identity.current(req.getSession(false)), body)); }

    // —— 专家申请 ——
    @PostMapping("/expert-applications") public Object applyExpert(@RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.applyExpert(identity.current(req.getSession(false)), body)); }
    @GetMapping("/expert-applications") public Object applications(@RequestParam Map<String,String> query, HttpServletRequest req) { return ApiResponse.ok(data.list(identity.current(req.getSession(false)), "expert-applications", query)); }
    @GetMapping("/expert-applications/{id:[0-9]+}") public Object application(@PathVariable long id, HttpServletRequest req) { return ApiResponse.ok(data.detail(identity.current(req.getSession(false)), "expert-applications", id)); }
    @PostMapping("/expert-applications/{id:[0-9]+}/approve") public Object approveExpert(@PathVariable long id, @RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.approveExpert(identity.current(req.getSession(false)), id, body)); }
    @PostMapping("/expert-applications/{id:[0-9]+}/return") public Object returnApplication(@PathVariable long id, @RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.returnApplication(identity.current(req.getSession(false)), id, body)); }

    // —— 专家目录 ——
    @GetMapping("/experts") public Object experts(@RequestParam Map<String,String> query, HttpServletRequest req) { return ApiResponse.ok(data.listExperts(identity.reader(req.getSession(false)), query)); }
    @GetMapping("/experts/{id:[0-9]+}") public Object expert(@PathVariable long id, HttpServletRequest req) { return ApiResponse.ok(data.detail(identity.reader(req.getSession(false)), "experts", id)); }

    // —— 专家问题 ——
    @GetMapping("/expert-questions") public Object questions(@RequestParam Map<String,String> query, HttpServletRequest req) { return ApiResponse.ok(data.list(identity.reader(req.getSession(false)), "expert-questions", query)); }
    @GetMapping("/expert-questions/{id:[0-9]+}") public Object question(@PathVariable long id, HttpServletRequest req) { return ApiResponse.ok(data.getQuestionDetail(identity.reader(req.getSession(false)), id)); }
    @PostMapping("/expert-questions") public Object createQuestion(@RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.createQuestion(identity.current(req.getSession(false)), body)); }
    @PostMapping("/expert-questions/{id:[0-9]+}/assign") public Object assign(@PathVariable long id, @RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.assignQuestion(identity.current(req.getSession(false)), id, body)); }
    @PostMapping("/expert-questions/{id:[0-9]+}/accept") public Object accept(@PathVariable long id, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.acceptQuestion(identity.current(req.getSession(false)), id)); }
    @PostMapping("/expert-questions/{id:[0-9]+}/reject") public Object reject(@PathVariable long id, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.rejectQuestion(identity.current(req.getSession(false)), id)); }
    @PostMapping("/expert-questions/{id:[0-9]+}/messages") public Object addMessage(@PathVariable long id, @RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.addMessage(identity.current(req.getSession(false)), id, body)); }
    @PostMapping("/expert-questions/{id:[0-9]+}/close") public Object close(@PathVariable long id, @RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.closeQuestion(identity.current(req.getSession(false)), id, body)); }
    // 关闭后：自己关闭可直接重开，他人关闭需申请；已关闭问题可申请公开。
    @PostMapping("/expert-questions/{id:[0-9]+}/reopen") public Object reopen(@PathVariable long id, @RequestBody(required = false) Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.reopenQuestion(identity.current(req.getSession(false)), id, body == null ? Map.of() : body)); }
    @PostMapping("/expert-questions/{id:[0-9]+}/reopen/approve") public Object approveReopen(@PathVariable long id, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.approveReopen(identity.current(req.getSession(false)), id)); }
    @PostMapping("/expert-questions/{id:[0-9]+}/reopen/reject") public Object rejectReopen(@PathVariable long id, @RequestBody(required = false) Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.rejectReopen(identity.current(req.getSession(false)), id, body == null ? Map.of() : body)); }
    @PostMapping("/expert-questions/{id:[0-9]+}/public") public Object decidePublic(@PathVariable long id, @RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.decidePublic(identity.current(req.getSession(false)), id, body)); }

    // —— 专业复核 ——
    @GetMapping("/verifications") public Object verifications(@RequestParam Map<String,String> query, HttpServletRequest req) { return ApiResponse.ok(data.list(identity.current(req.getSession(false)), "verifications", query)); }
    @GetMapping("/verifications/{id:[0-9]+}") public Object verification(@PathVariable long id, HttpServletRequest req) { return ApiResponse.ok(data.detail(identity.current(req.getSession(false)), "verifications", id)); }
    @PostMapping("/verifications") public Object createVerification(@RequestBody Map<String,Object> body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.createVerification(identity.current(req.getSession(false)), body)); }

    // —— 批量删除 ——
    public record Batch(List<String> ids) {}
    @PostMapping("/{resource}/batch-delete") public Object batch(@PathVariable String resource, @RequestBody Batch body, HttpServletRequest req) { identity.csrf(req); return ApiResponse.ok(data.batchDelete(identity.current(req.getSession(false)), resource, body.ids())); }
}
