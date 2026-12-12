package cn.edu.bjfu.senzhi.modules.recognition.storage;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.recognition.entity.FileRecord;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.FileRecordMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.SpeciesSampleMapper;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUser;
import cn.edu.bjfu.senzhi.modules.recognition.vo.FileInfoVO;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.DigestInputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
@ConditionalOnProperty(prefix = "senzhi.recognition", name = "enabled", havingValue = "true")
public class FileStorageService {

    private final FileRecordMapper fileRecordMapper;
    private final SpeciesSampleMapper sampleMapper;
    private final MediaTypeDetector mediaTypeDetector;
    private final RecognitionStorageProperties properties;

    public FileStorageService(
            FileRecordMapper fileRecordMapper,
            SpeciesSampleMapper sampleMapper,
            RecognitionStorageProperties properties) {
        this.fileRecordMapper = fileRecordMapper;
        this.sampleMapper = sampleMapper;
        this.mediaTypeDetector = new MediaTypeDetector();
        this.properties = properties;
    }

    public FileInfoVO upload(MultipartFile file, CurrentUser user) {
        if (file == null || file.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMPTY_FILE", "请选择要上传的文件");
        }
        if (file.getSize() > properties.getMaxFileSize().toBytes()) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "文件超过大小限制");
        }

        DetectedMedia detected = detect(file);
        Path root = properties.getRoot().toAbsolutePath().normalize();
        Path temporary = null;
        Path destination = null;
        try {
            Files.createDirectories(root);
            temporary = Files.createTempFile(root, ".upload-", ".tmp");
            String sha256 = copyAndDigest(file, temporary);
            Path monthDirectory = root.resolve(LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM")));
            Files.createDirectories(monthDirectory);
            String generatedName = UUID.randomUUID() + "." + detected.extension();
            destination = monthDirectory.resolve(generatedName);
            move(temporary, destination);
            temporary = null;

            FileRecord record = new FileRecord();
            record.setUploadedBy(user.userId());
            record.setOriginalName(safeOriginalName(file.getOriginalFilename()));
            record.setStorageKey(root.relativize(destination).toString().replace('\\', '/'));
            record.setMimeType(detected.mimeType());
            record.setSizeBytes(file.getSize());
            record.setSha256(sha256);
            record.setCreatedAt(LocalDateTime.now());
            fileRecordMapper.insert(record);
            return toVO(record, detected.mediaType());
        } catch (RuntimeException | IOException exception) {
            deleteQuietly(destination);
            if (exception instanceof ApiException apiException) {
                throw apiException;
            }
            throw new IllegalStateException("文件保存失败", exception);
        } finally {
            deleteQuietly(temporary);
        }
    }

    public FileInfoVO getInfo(long fileId, CurrentUser user) {
        FileRecord record = requireReadable(fileId, user);
        return toVO(record, detectedMediaType(record.getMimeType()));
    }

    public StoredMedia openContent(long fileId, CurrentUser user) {
        FileRecord record = requireReadable(fileId, user);
        return storedMedia(record);
    }

    /** ExecutionMediaService calls this only after confirming the user's task access and file relation. */
    public StoredMedia openContentForAuthorizedTaskMedia(long fileId) {
        return storedMedia(findRecord(fileId));
    }

    private StoredMedia storedMedia(FileRecord record) {
        Path root = properties.getRoot().toAbsolutePath().normalize();
        Path file = root.resolve(record.getStorageKey()).normalize();
        if (!file.startsWith(root) || !Files.isRegularFile(file)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "FILE_NOT_FOUND", "文件不存在");
        }
        return new StoredMedia(file, record.getMimeType(), record.getOriginalName());
    }

    protected FileRecord findRecord(long fileId) {
        FileRecord record = fileRecordMapper.findById(fileId);
        if (record == null || record.getDeletedAt() != null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "FILE_NOT_FOUND", "文件不存在");
        }
        return record;
    }

    protected FileRecord requireReadable(long fileId, CurrentUser user) {
        FileRecord record = findRecord(fileId);
        if (user != null && user.isOwner(record.getUploadedBy())) {
            return record;
        }
        if (sampleMapper.existsApprovedPublicSampleByFileId(fileId)) {
            return record;
        }
        if (user != null && user.organizationId() != null
                && sampleMapper.existsOrgSampleByFileIdAndOrganization(fileId, user.organizationId())) {
            return record;
        }
        if (user == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "请先登录后再操作");
        }
        throw new ApiException(HttpStatus.FORBIDDEN, "FORBIDDEN", "无权访问该文件");
    }

    private DetectedMedia detect(MultipartFile file) {
        try (InputStream input = file.getInputStream()) {
            return mediaTypeDetector.detect(file.getOriginalFilename(), input.readNBytes(16));
        } catch (IOException exception) {
            throw new IllegalStateException("读取上传文件失败", exception);
        }
    }

    private String copyAndDigest(MultipartFile file, Path destination) throws IOException {
        MessageDigest digest = sha256();
        byte[] buffer = new byte[8192];
        long total = 0;
        try (InputStream input = file.getInputStream();
             DigestInputStream digestInput = new DigestInputStream(input, digest);
             OutputStream output = Files.newOutputStream(destination)) {
            int count;
            while ((count = digestInput.read(buffer)) != -1) {
                total += count;
                if (total > properties.getMaxFileSize().toBytes()) {
                    throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "文件超过大小限制");
                }
                output.write(buffer, 0, count);
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 unavailable", exception);
        }
    }

    private void move(Path source, Path destination) throws IOException {
        try {
            Files.move(source, destination, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
            Files.move(source, destination);
        }
    }

    private void deleteQuietly(Path path) {
        if (path == null) {
            return;
        }
        try {
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // Cleanup is best effort; the database failure remains the primary error.
        }
    }

    private String safeOriginalName(String originalName) {
        if (originalName == null || originalName.isBlank()) {
            return "unnamed";
        }
        String name = Path.of(originalName).getFileName().toString();
        return name.length() > 255 ? name.substring(name.length() - 255) : name;
    }

    private String detectedMediaType(String mimeType) {
        return mimeType.toLowerCase(Locale.ROOT).startsWith("image/") ? "IMAGE" : "AUDIO";
    }

    private FileInfoVO toVO(FileRecord record, String mediaType) {
        return new FileInfoVO(
                Long.toString(record.getId()),
                record.getOriginalName(),
                record.getMimeType(),
                mediaType,
                record.getSizeBytes(),
                record.getSha256(),
                record.getCreatedAt());
    }
}
