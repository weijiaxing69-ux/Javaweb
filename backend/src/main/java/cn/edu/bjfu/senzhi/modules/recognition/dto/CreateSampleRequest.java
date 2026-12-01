package cn.edu.bjfu.senzhi.modules.recognition.dto;

import jakarta.validation.constraints.NotBlank;

public record CreateSampleRequest(
        @NotBlank(message = "fileId 不能为空") String fileId,
        String speciesId,
        String collectedAt,
        String workAreaId,
        String visibility) {
}
