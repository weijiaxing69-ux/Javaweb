package cn.edu.bjfu.senzhi.modules.recognition.dto;

public record UpdateSampleRequest(
        String speciesId,
        String collectedAt,
        String workAreaId,
        String visibility) {
}
