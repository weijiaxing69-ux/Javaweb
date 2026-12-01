package cn.edu.bjfu.senzhi.modules.recognition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.recognition.entity.FileRecord;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.FileRecordMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.FileRelationMapper;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUser;
import java.util.Set;
import org.junit.jupiter.api.Test;

class FileRelationServiceTest {

    @Test
    void rejectsUnknownTargetTypeBeforeWriting() {
        FileRelationService service = service();

        assertThatThrownBy(() -> service.link(5L, "UNKNOWN", 7L, "ATTACHMENT", user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> {
                    assertThat(((ApiException) error).getStatus().value()).isEqualTo(400);
                });
    }

    @Test
    void rejectsLinkingAnotherUsersPrivateFile() {
        FileRecordMapper files = mock(FileRecordMapper.class);
        FileRecord record = new FileRecord();
        record.setId(5L);
        record.setUploadedBy(99L);
        when(files.findById(5L)).thenReturn(record);
        FileRelationService service = new FileRelationService(files, mock(FileRelationMapper.class));

        assertThatThrownBy(() -> service.link(5L, "ARTICLE", 7L, "ATTACHMENT", user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> {
                    assertThat(((ApiException) error).getStatus().value()).isEqualTo(403);
                });
    }

    @Test
    void linksOwnedFileWithAllowedTarget() {
        FileRecordMapper files = mock(FileRecordMapper.class);
        FileRelationMapper relations = mock(FileRelationMapper.class);
        FileRecord record = new FileRecord();
        record.setId(5L);
        record.setUploadedBy(42L);
        when(files.findById(5L)).thenReturn(record);
        FileRelationService service = new FileRelationService(files, relations);

        service.link(5L, "ARTICLE", 7L, "ATTACHMENT", user(42L));

        verify(relations).insert(any());
    }

    private FileRelationService service() {
        return new FileRelationService(mock(FileRecordMapper.class), mock(FileRelationMapper.class));
    }

    private CurrentUser user(long id) {
        return new CurrentUser(id, 7L, Set.of("REGISTERED_USER"));
    }
}
