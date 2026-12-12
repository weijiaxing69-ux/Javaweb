package cn.edu.bjfu.senzhi.modules.recognition.storage;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class MediaTypeDetector {

    public DetectedMedia detect(String originalName, byte[] content) {
        DetectedMedia detected = detectContent(content);
        String extension = extension(originalName);
        if (detected == null || !extensionMatches(detected.extension(), extension)) {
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
        if ((content[0] & 0xFF) == 0x1A && (content[1] & 0xFF) == 0x45
                && (content[2] & 0xFF) == 0xDF && (content[3] & 0xFF) == 0xA3) {
            return new DetectedMedia("audio/webm", "AUDIO", "webm");
        }
        if (ascii(content, 0, "OggS")) {
            return new DetectedMedia("audio/ogg", "AUDIO", "ogg");
        }
        if (ascii(content, 0, "fLaC")) {
            return new DetectedMedia("audio/flac", "AUDIO", "flac");
        }
        if (ascii(content, 0, "#!AMR")) {
            return new DetectedMedia("audio/amr", "AUDIO", "amr");
        }
        if (ascii(content, 0, "FORM")
                && (ascii(content, 8, "AIFF") || ascii(content, 8, "AIFC"))) {
            return new DetectedMedia("audio/aiff", "AUDIO", "aiff");
        }
        if (ascii(content, 4, "ftyp")
                && (ascii(content, 8, "M4A ") || ascii(content, 8, "M4B ")
                || ascii(content, 8, "mp42") || ascii(content, 8, "isom"))) {
            return new DetectedMedia("audio/mp4", "AUDIO", "m4a");
        }
        if ((content[0] & 0xFF) == 0xFF && (content[1] & 0xF6) == 0xF0) {
            return new DetectedMedia("audio/aac", "AUDIO", "aac");
        }
        if (ascii(content, 0, "ID3")
                || ((content[0] & 0xFF) == 0xFF && (content[1] & 0xE0) == 0xE0)) {
            return new DetectedMedia("audio/mpeg", "AUDIO", "mp3");
        }
        return null;
    }

    private boolean extensionMatches(String detectedExtension, String extension) {
        if (detectedExtension.equals(extension)) {
            return true;
        }
        if ("ogg".equals(detectedExtension)) {
            return Set.of("oga", "opus").contains(extension);
        }
        if ("aiff".equals(detectedExtension)) {
            return "aif".equals(extension);
        }
        if ("webm".equals(detectedExtension)) {
            return "weba".equals(extension);
        }
        if ("m4a".equals(detectedExtension)) {
            return Set.of("m4b", "mp4").contains(extension);
        }
        return false;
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
                "UNSUPPORTED_MEDIA_TYPE",
                "仅支持 JPEG、PNG、WEBP、GIF，以及 MP3、WAV、M4A、AAC、OGG、Opus、WebM、FLAC、AMR、AIFF 音频文件");
    }
}
