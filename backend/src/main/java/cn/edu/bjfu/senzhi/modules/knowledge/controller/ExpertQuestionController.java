package cn.edu.bjfu.senzhi.modules.knowledge.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.common.security.SessionIdentity;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.ExpertHandoffRequest;
import cn.edu.bjfu.senzhi.modules.knowledge.dto.ExpertReplyRequest;
import cn.edu.bjfu.senzhi.modules.knowledge.service.ExpertQuestionService;
import cn.edu.bjfu.senzhi.modules.knowledge.view.ExpertQuestionView;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.*;

/**
 * 问答转专家求助入口。
 *
 * <p>普通用户把自己的未命中回答转成专家问题；专家/管理员查看、受理和答复。
 * 数据写入平台共享的 expert_question / expert_message 表，便于成员4的社区模块继续扩展。</p>
 */
@RestController
@RequestMapping("/api/knowledge")
@ConditionalOnProperty(name="senzhi.knowledge.enabled",havingValue="true")
public class ExpertQuestionController {
    private final ExpertQuestionService service;
    private final SessionIdentity identity;

    public ExpertQuestionController(ExpertQuestionService service,SessionIdentity identity) {
        this.service=service;this.identity=identity;
    }

    @PostMapping("/chat-sessions/{sessionId}/expert-questions")
    public ApiResponse<ExpertQuestionView> handoff(@PathVariable long sessionId,
                                                   @RequestBody ExpertHandoffRequest body,
                                                   HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(service.createHandoff(actor(request),sessionId,body));
    }

    @GetMapping("/expert-questions")
    public ApiResponse<PageResult<ExpertQuestionView>> list(
        @RequestParam(required=false) String status,
        @RequestParam(defaultValue="1") int page,
        @RequestParam(defaultValue="20") int pageSize,
        HttpServletRequest request
    ) {
        return ApiResponse.ok(service.list(actor(request),status,page,pageSize));
    }

    @GetMapping("/expert-questions/{questionId}")
    public ApiResponse<ExpertQuestionView> detail(@PathVariable long questionId,
                                                  HttpServletRequest request) {
        return ApiResponse.ok(service.detail(actor(request),questionId));
    }

    @PostMapping("/expert-questions/{questionId}/accept")
    public ApiResponse<ExpertQuestionView> accept(@PathVariable long questionId,
                                                  HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(service.accept(actor(request),questionId));
    }

    @PostMapping("/expert-questions/{questionId}/reply")
    public ApiResponse<ExpertQuestionView> reply(@PathVariable long questionId,
                                                 @RequestBody ExpertReplyRequest body,
                                                 HttpServletRequest request) {
        identity.csrf(request);
        return ApiResponse.ok(service.reply(actor(request),questionId,body));
    }

    private SessionIdentity.Principal actor(HttpServletRequest request) {
        return identity.current(request.getSession(false));
    }
}
