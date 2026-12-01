package cn.edu.bjfu.senzhi.modules.recognition.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.recognition.entity.FileRecord;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.FileRecordMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.SpeciesSampleMapper;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUser;
import cn.edu.bjfu.senzhi.modules.recognition.vo.FileInfoVO;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.util.unit.DataSize;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void storesGeneratedFileNameAndReturnsNoAbsolutePath() throws Exception {
        FileRecordMapper mapper = mock(FileRecordMapper.class);
        when(mapper.insert(any())).thenAnswer(invocation -> {
            invocation.<FileRecord>getArgument(0).setId(501L);
            return 1;
        });
        RecognitionStorageProperties properties = properties();
        FileStorageService service = new FileStorageService(mapper, mock(SpeciesSampleMapper.class), properties);
        MockMultipartFile file = new MockMultipartFile(
                "file", "original.png", "image/png",
                new byte[] {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3});

        FileInfoVO result = service.upload(file, user(42L));

        assertThat(result.fileId()).isEqualTo("501");
        assertThat(result.originalName()).isEqualTo("original.png");
        assertThat(result.sha256()).hasSize(64);
        assertThat(result.toString()).doesNotContain(tempDir.toString());
        try (var files = Files.walk(tempDir)) {
            assertThat(files.filter(Files::isRegularFile).count()).isEqualTo(1);
        }
    }

    @Test
    void deletesStoredFileWhenDatabaseInsertFails() throws Exception {
        FileRecordMapper mapper = mock(FileRecordMapper.class);
        when(mapper.insert(any())).thenThrow(new IllegalStateException("database down"));
        FileStorageService service = new FileStorageService(mapper, mock(SpeciesSampleMapper.class), properties());
        MockMultipartFile file = new MockMultipartFile(
                "file", "original.jpg", "image/jpeg",
                new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1});

        assertThatThrownBy(() -> service.upload(file, user(42L)))
                .isInstanceOf(IllegalStateException.class);
        try (var files = Files.walk(tempDir)) {
            assertThat(files.filter(Files::isRegularFile).count()).isZero();
        }
    }

    @Test
    void rejectsPrivateFileReadByAnotherUser() throws Exception {
        Path stored = tempDir.resolve("media");
        Files.createDirectories(stored);
        Files.writeString(stored.resolve("secret.png"), "private");
        FileRecordMapper mapper = mock(FileRecordMapper.class);
        FileRecord record = new FileRecord();
        record.setId(9L);
        record.setUploadedBy(42L);
        record.setStorageKey("media/secret.png");
        record.setMimeType("image/png");
        when(mapper.findById(9L)).thenReturn(record);
        FileStorageService service = new FileStorageService(mapper, mock(SpeciesSampleMapper.class), properties());

        assertThatThrownBy(() -> service.openContent(9L, user(99L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus().value()).isEqualTo(403));
    }

    @Test
    void allowsApprovedPublicSampleMediaForAnotherUser() throws Exception {
        Path stored = tempDir.resolve("media");
        Files.createDirectories(stored);
        Files.writeString(stored.resolve("public.png"), "public");
        FileRecordMapper files = mock(FileRecordMapper.class);
        SpeciesSampleMapper samples = mock(SpeciesSampleMapper.class);
        FileRecord record = new FileRecord();
        record.setId(10L);
        record.setUploadedBy(42L);
        record.setStorageKey("media/public.png");
        record.setMimeType("image/png");
        when(files.findById(10L)).thenReturn(record);
        when(samples.existsApprovedPublicSampleByFileId(10L)).thenReturn(true);
        FileStorageService service = new FileStorageService(files, samples, properties());

        StoredMedia media = service.openContent(10L, user(99L));

        assertThat(media.path()).isEqualTo(stored.resolve("public.png"));
    }

    @Test
    void allowsAnonymousReadOfApprovedPublicSampleMedia() throws Exception {
        Path stored = tempDir.resolve("media");
        Files.createDirectories(stored);
        Files.writeString(stored.resolve("public.png"), "public");
        FileRecordMapper files = mock(FileRecordMapper.class);
        SpeciesSampleMapper samples = mock(SpeciesSampleMapper.class);
        FileRecord record = new FileRecord();
        record.setId(10L);
        record.setUploadedBy(42L);
        record.setStorageKey("media/public.png");
        record.setMimeType("image/png");
        when(files.findById(10L)).thenReturn(record);
        when(samples.existsApprovedPublicSampleByFileId(10L)).thenReturn(true);
        FileStorageService service = new FileStorageService(files, samples, properties());

        assertThat(service.openContent(10L, null).path()).isEqualTo(stored.resolve("public.png"));
    }

    @Test
    void rejectsAnonymousReadOfPrivateMedia() throws Exception {
        FileRecordMapper files = mock(FileRecordMapper.class);
        FileRecord record = new FileRecord();
        record.setId(9L);
        record.setUploadedBy(42L);
        record.setStorageKey("missing.png");
        record.setMimeType("image/png");
        when(files.findById(9L)).thenReturn(record);
        FileStorageService service = new FileStorageService(
                files, mock(SpeciesSampleMapper.class), properties());

        assertThatThrownBy(() -> service.openContent(9L, null))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).getStatus().value()).isEqualTo(401));
    }

    private RecognitionStorageProperties properties() {
        RecognitionStorageProperties properties = new RecognitionStorageProperties();
        properties.setRoot(tempDir);
        properties.setMaxFileSize(DataSize.ofMegabytes(20));
        return properties;
    }

    private CurrentUser user(long id) {
        return new CurrentUser(id, 7L, Set.of("REGISTERED_USER"));
    }
}
