package cn.edu.bjfu.senzhi.modules.recognition.vo;

import java.time.LocalDateTime;

public record FileInfoVO(
        String fileId,
        String originalName,
        String mimeType,
        String mediaType,
        long sizeBytes,
        String sha256,
        LocalDateTime createdAt) {
}
