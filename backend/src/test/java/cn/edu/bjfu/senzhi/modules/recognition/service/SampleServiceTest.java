package cn.edu.bjfu.senzhi.modules.recognition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.recognition.dto.BatchIdsRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.CreateSampleRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.SampleQuery;
import cn.edu.bjfu.senzhi.modules.recognition.entity.FileRecord;
import cn.edu.bjfu.senzhi.modules.recognition.entity.SpeciesSample;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.FileRecordMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.SpeciesSampleMapper;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUser;
import cn.edu.bjfu.senzhi.modules.recognition.vo.BatchDeleteResult;
import cn.edu.bjfu.senzhi.modules.recognition.vo.SampleVO;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SampleServiceTest {

    @Test
    void rejectsSampleCreatedFromAnotherUsersFile() {
        FileRecordMapper files = mock(FileRecordMapper.class);
        when(files.findById(5L)).thenReturn(file(5L, 99L, "image/png", "a".repeat(64)));
        SampleService service = new SampleService(files, mock(SpeciesSampleMapper.class));

        assertThatThrownBy(() -> service.create(request("5", null), user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertStatus(error, 403));
    }

    @Test
    void rejectsDuplicateContentBeforeInsertingAnotherSample() {
        FileRecordMapper files = mock(FileRecordMapper.class);
        SpeciesSampleMapper samples = mock(SpeciesSampleMapper.class);
        when(files.findById(5L)).thenReturn(file(5L, 42L, "image/png", "a".repeat(64)));
        when(samples.findByContentSha256("a".repeat(64))).thenReturn(new SpeciesSample());
        SampleService service = new SampleService(files, samples);

        assertThatThrownBy(() -> service.create(request("5", null), user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertStatus(error, 409));
    }

    @Test
    void createsPendingPrivateSampleWithoutSpecies() {
        FileRecordMapper files = mock(FileRecordMapper.class);
        SpeciesSampleMapper samples = mock(SpeciesSampleMapper.class);
        when(files.findById(5L)).thenReturn(file(5L, 42L, "audio/mpeg", "b".repeat(64)));
        when(samples.insert(any())).thenAnswer(invocation -> {
            invocation.<SpeciesSample>getArgument(0).setId(81L);
            return 1;
        });
        SampleService service = new SampleService(files, samples);

        SampleVO result = service.create(request("5", ""), user(42L));

        assertThat(result.sampleId()).isEqualTo("81");
        assertThat(result.mediaType()).isEqualTo("AUDIO");
        assertThat(result.speciesId()).isNull();
        verify(samples).findByContentSha256("b".repeat(64));
    }

    @Test
    void rejectsReadingAnotherUsersPrivateSample() {
        SpeciesSampleMapper samples = mock(SpeciesSampleMapper.class);
        SpeciesSample stored = sample(81L, 99L, "PRIVATE");
        when(samples.findById(81L)).thenReturn(stored);
        SampleService service = new SampleService(mock(FileRecordMapper.class), samples);

        assertThatThrownBy(() -> service.get(81L, user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertStatus(error, 403));
    }

    @Test
    void returnsWorkAreaReferenceForEditing() {
        SpeciesSampleMapper samples = mock(SpeciesSampleMapper.class);
        SpeciesSample stored = sample(81L, 42L, "PRIVATE");
        stored.setFileId(5L);
        stored.setWorkAreaId(8L);
        when(samples.findById(81L)).thenReturn(stored);
        SampleService service = new SampleService(mock(FileRecordMapper.class), samples);

        SampleVO result = service.get(81L, user(42L));

        assertThat(result.workAreaId()).isEqualTo("8");
    }

    @Test
    void rejectsDeletingSampleLinkedToObservation() {
        SpeciesSampleMapper samples = mock(SpeciesSampleMapper.class);
        when(samples.findById(81L)).thenReturn(sample(81L, 42L, "PRIVATE"));
        when(samples.countObservationLinks(81L)).thenReturn(1L);
        SampleService service = new SampleService(mock(FileRecordMapper.class), samples);

        assertThatThrownBy(() -> service.delete(81L, user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertStatus(error, 409));
    }

    @Test
    void batchDeleteReturnsSuccessAndFailureDetails() {
        SpeciesSampleMapper samples = mock(SpeciesSampleMapper.class);
        when(samples.findById(81L)).thenReturn(sample(81L, 42L, "PRIVATE"));
        when(samples.softDelete(81L)).thenReturn(1);
        when(samples.findById(82L)).thenReturn(null);
        SampleService service = new SampleService(mock(FileRecordMapper.class), samples);

        BatchDeleteResult result = service.batchDelete(new BatchIdsRequest(List.of("81", "82")), user(42L));

        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failures()).singleElement().satisfies(failure -> {
            assertThat(failure.id()).isEqualTo("82");
            assertThat(failure.code()).isEqualTo("SAMPLE_NOT_FOUND");
        });
    }

    @Test
    void listConvertsScopeAndCapsPageSize() {
        SpeciesSampleMapper samples = mock(SpeciesSampleMapper.class);
        when(samples.findPage(any(), anyLong())).thenReturn(List.of());
        when(samples.count(any())).thenReturn(0L);
        SampleService service = new SampleService(mock(FileRecordMapper.class), samples);
        SampleQuery query = new SampleQuery();
        query.setPage("0");
        query.setPageSize("500");
        query.setUnidentifiedOnly("true");
        query.setOrganizationOnly("true");

        service.list(query, user(42L));

        verify(samples).findPage(any(), anyLong());
    }

    private void assertStatus(Throwable error, int status) {
        assertThat(((ApiException) error).getStatus().value()).isEqualTo(status);
    }

    private FileRecord file(long id, long uploadedBy, String mimeType, String sha) {
        FileRecord record = new FileRecord();
        record.setId(id);
        record.setUploadedBy(uploadedBy);
        record.setMimeType(mimeType);
        record.setSha256(sha);
        record.setSizeBytes(10);
        return record;
    }

    private SpeciesSample sample(long id, long createdBy, String visibility) {
        SpeciesSample sample = new SpeciesSample();
        sample.setId(id);
        sample.setCreatedBy(createdBy);
        sample.setVisibility(visibility);
        sample.setReviewStatus("PENDING");
        return sample;
    }

    private CreateSampleRequest request(String fileId, String speciesId) {
        return new CreateSampleRequest(fileId, speciesId, null, null, "PRIVATE");
    }

    private CurrentUser user(long id) {
        return new CurrentUser(id, 7L, Set.of("REGISTERED_USER"));
    }
}
