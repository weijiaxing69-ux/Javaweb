package cn.edu.bjfu.senzhi.modules.execution.exception;

import org.springframework.http.HttpStatus;

public class PlanDraftException extends RuntimeException {
    private final HttpStatus status;
    private final String code;

    public PlanDraftException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus getStatus() { return status; }
    public String getCode() { return code; }

    public static PlanDraftException badRequest(String message) {
        return new PlanDraftException(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", message);
    }

    public static PlanDraftException conflict(String message) {
        return new PlanDraftException(HttpStatus.CONFLICT, "CONFLICT", message);
    }

    public static PlanDraftException notFound(String message) {
        return new PlanDraftException(HttpStatus.NOT_FOUND, "NOT_FOUND", message);
    }

    public static PlanDraftException integrationRequired() {
        return new PlanDraftException(HttpStatus.SERVICE_UNAVAILABLE, "INTEGRATION_REQUIRED",
                "计划草稿读写暂不可用：登录身份与任务权限服务尚未接入。");
    }

    public static PlanDraftException publicationIntegrationRequired() {
        return new PlanDraftException(HttpStatus.SERVICE_UNAVAILABLE, "INTEGRATION_REQUIRED",
                "计划发布暂不可用：成员1/5身份、任务锁定与计划绑定服务尚未接入。");
    }

    public static PlanDraftException executionIntegrationRequired() {
        return new PlanDraftException(HttpStatus.SERVICE_UNAVAILABLE, "INTEGRATION_REQUIRED",
                "现场执行与架次记录暂不可用：成员1登录身份和成员5任务服务尚未接入。");
    }
}
