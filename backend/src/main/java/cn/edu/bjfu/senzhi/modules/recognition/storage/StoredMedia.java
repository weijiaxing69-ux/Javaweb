package cn.edu.bjfu.senzhi.modules.recognition.storage;

import java.nio.file.Path;

public record StoredMedia(Path path, String mimeType, String originalName) {
}
