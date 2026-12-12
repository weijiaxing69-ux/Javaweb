package cn.edu.bjfu.senzhi.modules.execution.dto;

import jakarta.validation.constraints.Size;

/** 作业人员提交成果时的说明；留空时由服务端生成默认摘要。 */
public record SubmitResultsRequest(
        @Size(max = 2000, message = "提交说明不能超过2000字")
        String summary) {
}
