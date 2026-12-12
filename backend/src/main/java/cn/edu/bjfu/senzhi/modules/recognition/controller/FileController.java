package cn.edu.bjfu.senzhi.modules.recognition.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUserProvider;
import cn.edu.bjfu.senzhi.modules.recognition.storage.FileStorageService;
import cn.edu.bjfu.senzhi.modules.recognition.storage.StoredMedia;
import cn.edu.bjfu.senzhi.modules.recognition.support.IdParser;
import cn.edu.bjfu.senzhi.modules.recognition.vo.FileInfoVO;
import java.io.IOException;
import java.nio.file.Files;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@ConditionalOnProperty(prefix = "senzhi.recognition", name = "enabled", havingValue = "true")
@RequestMapping("/api/recognition/files")
public class FileController {

    private final FileStorageService fileStorageService;
    private final CurrentUserProvider currentUserProvider;

    public FileController(FileStorageService fileStorageService, CurrentUserProvider currentUserProvider) {
        this.fileStorageService = fileStorageService;
        this.currentUserProvider = currentUserProvider;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<FileInfoVO> upload(@RequestPart("file") MultipartFile file) {
        return ApiResponse.ok(fileStorageService.upload(file, currentUserProvider.currentUser()));
    }

    @GetMapping("/{fileId}")
    public ApiResponse<FileInfoVO> getInfo(@PathVariable String fileId) {
        long id = IdParser.require(fileId, "fileId");
        return ApiResponse.ok(fileStorageService.getInfo(id, currentUserProvider.currentUser()));
    }

    @GetMapping("/{fileId}/content")
    public ResponseEntity<Resource> content(@PathVariable String fileId) throws IOException {
        long id = IdParser.require(fileId, "fileId");
        StoredMedia media = fileStorageService.openContent(
                id, currentUserProvider.optionalCurrentUser().orElse(null));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(media.mimeType()))
                .contentLength(Files.size(media.path()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(media.originalName()).build().toString())
                .body(new FileSystemResource(media.path()));
    }
}
