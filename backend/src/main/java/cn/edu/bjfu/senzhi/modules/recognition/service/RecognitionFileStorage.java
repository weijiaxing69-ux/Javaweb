package cn.edu.bjfu.senzhi.modules.recognition.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/** 将用户上传的识别图片保存在后端私有目录，不直接公开磁盘路径。 */
@Component
public class RecognitionFileStorage {
    private final Path root;

    public RecognitionFileStorage(
            @Value("${senzhi.storage.local-root:./runtime/uploads}") String root) {
        this.root = Paths.get(root).toAbsolutePath().normalize();
    }

    public String save(byte[] bytes, String extension) {
        String key = "recognition/" + UUID.randomUUID() + extension;
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "无法保存上传文件");
        }
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, bytes, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
            return key;
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "无法保存上传图片，请检查服务端存储目录权限");
        }
    }

    public void delete(String key) {
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) return;
        try {
            Files.deleteIfExists(target);
        } catch (IOException ignored) {
            // 清理失败不会覆盖原始数据库异常；孤立文件可由后续清理任务处理。
        }
    }

    public static String extensionFor(String mimeType) {
        return switch (mimeType) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/bmp" -> ".bmp";
            default -> throw new IllegalArgumentException("不支持的图片格式");
        };
    }
}
