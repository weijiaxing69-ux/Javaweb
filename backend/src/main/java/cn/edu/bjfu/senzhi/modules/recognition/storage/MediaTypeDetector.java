package cn.edu.bjfu.senzhi.modules.recognition.storage;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class MediaTypeDetector {

    public DetectedMedia detect(String originalName, byte[] content) {
        DetectedMedia detected = detectContent(content);
        String extension = extension(originalName);
        if (detected == null || !detected.extension().equals(extension)) {
            throw unsupported();
        }
        return detected;
    }

    private DetectedMedia detectContent(byte[] content) {
        if (content == null || content.length < 4) {
            return null;
        }
        if ((content[0] & 0xFF) == 0xFF && (content[1] & 0xFF) == 0xD8 && (content[2] & 0xFF) == 0xFF) {
            return new DetectedMedia("image/jpeg", "IMAGE", "jpg");
        }
        if ((content[0] & 0xFF) == 0x89 && ascii(content, 1, "PNG")) {
            return new DetectedMedia("image/png", "IMAGE", "png");
        }
        if (ascii(content, 0, "GIF87a") || ascii(content, 0, "GIF89a")) {
            return new DetectedMedia("image/gif", "IMAGE", "gif");
        }
        if (ascii(content, 0, "RIFF") && content.length >= 12 && ascii(content, 8, "WEBP")) {
            return new DetectedMedia("image/webp", "IMAGE", "webp");
        }
        if (ascii(content, 0, "RIFF") && content.length >= 12 && ascii(content, 8, "WAVE")) {
            return new DetectedMedia("audio/wav", "AUDIO", "wav");
        }
        if (ascii(content, 0, "ID3")
                || ((content[0] & 0xFF) == 0xFF && (content[1] & 0xE0) == 0xE0)) {
            return new DetectedMedia("audio/mpeg", "AUDIO", "mp3");
        }
        return null;
    }

    private boolean ascii(byte[] content, int offset, String expected) {
        byte[] bytes = expected.getBytes(StandardCharsets.US_ASCII);
        if (content.length < offset + bytes.length) {
            return false;
        }
        for (int index = 0; index < bytes.length; index++) {
            if (content[offset + index] != bytes[index]) {
                return false;
            }
        }
        return true;
    }

    private String extension(String originalName) {
        if (originalName == null) {
            return "";
        }
        int dot = originalName.lastIndexOf('.');
        if (dot < 0 || dot == originalName.length() - 1) {
            return "";
        }
        String extension = originalName.substring(dot + 1).toLowerCase(Locale.ROOT);
        return "jpeg".equals(extension) ? "jpg" : extension;
    }

    private ApiException unsupported() {
        return new ApiException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "UNSUPPORTED_MEDIA_TYPE", "仅支持 JPEG、PNG、WEBP、GIF、MP3 和 WAV 文件");
    }
}
