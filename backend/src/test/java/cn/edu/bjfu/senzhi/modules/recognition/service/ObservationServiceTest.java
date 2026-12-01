package cn.edu.bjfu.senzhi.modules.recognition.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import cn.edu.bjfu.senzhi.common.api.ApiException;
import cn.edu.bjfu.senzhi.modules.recognition.dto.BatchIdsRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.CreateObservationRequest;
import cn.edu.bjfu.senzhi.modules.recognition.dto.ObservationQuery;
import cn.edu.bjfu.senzhi.modules.recognition.dto.UpdateObservationRequest;
import cn.edu.bjfu.senzhi.modules.recognition.entity.Observation;
import cn.edu.bjfu.senzhi.modules.recognition.entity.SpeciesSample;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.ObservationMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.ObservationSampleMapper;
import cn.edu.bjfu.senzhi.modules.recognition.mapper.SpeciesSampleMapper;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUser;
import cn.edu.bjfu.senzhi.modules.recognition.vo.BatchDeleteResult;
import cn.edu.bjfu.senzhi.modules.recognition.vo.ObservationVO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ObservationServiceTest {

    @Test
    void rejectsUnpairedCoordinates() {
        ObservationService service = service(mock(ObservationMapper.class));
        CreateObservationRequest request = request();
        request.setLongitude("116.3");

        assertThatThrownBy(() -> service.create(request, user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertStatus(error, 400));
    }

    @Test
    void rejectsCoordinatesOutsideWgs84Range() {
        ObservationService service = service(mock(ObservationMapper.class));
        CreateObservationRequest request = request();
        request.setLongitude("181");
        request.setLatitude("40");

        assertThatThrownBy(() -> service.create(request, user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertStatus(error, 400));
    }

    @Test
    void createsDraftAndAssociatesOwnedSample() {
        ObservationMapper observations = mock(ObservationMapper.class);
        ObservationSampleMapper links = mock(ObservationSampleMapper.class);
        SpeciesSampleMapper samples = mock(SpeciesSampleMapper.class);
        when(samples.findById(81L)).thenReturn(ownedSample(81L, 42L));
        when(observations.insert(any())).thenAnswer(invocation -> {
            invocation.<Observation>getArgument(0).setId(301L);
            return 1;
        });
        ObservationService service = new ObservationService(samples, observations, links);
        CreateObservationRequest request = request();
        request.setSampleIds(List.of("81"));

        ObservationVO result = service.create(request, user(42L));

        assertThat(result.observationId()).isEqualTo("301");
        assertThat(result.status()).isEqualTo("DRAFT");
        assertThat(result.sampleIds()).containsExactly("81");
        verify(links).insert(301L, 81L);
    }

    @Test
    void rejectsEditingSubmittedObservation() {
        ObservationMapper observations = mock(ObservationMapper.class);
        when(observations.findById(301L)).thenReturn(ownedObservation(301L, 42L, "SUBMITTED"));
        ObservationService service = service(observations);

        assertThatThrownBy(() -> service.update(301L, updateRequest(), user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertStatus(error, 409));
        verify(observations, never()).update(any());
    }

    @Test
    void rejectsReadingAnotherUsersPrivateObservation() {
        ObservationMapper observations = mock(ObservationMapper.class);
        when(observations.findById(301L)).thenReturn(ownedObservation(301L, 99L, "DRAFT"));
        ObservationService service = service(observations);

        assertThatThrownBy(() -> service.get(301L, user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertStatus(error, 403));
    }

    @Test
    void returnsExecutionReferencesForEditing() {
        ObservationMapper observations = mock(ObservationMapper.class);
        Observation stored = ownedObservation(301L, 42L, "DRAFT");
        stored.setWorkAreaId(8L);
        stored.setExecutionId(9L);
        stored.setSiteId(10L);
        stored.setFlightId(11L);
        stored.setIdentifyTaskId(12L);
        when(observations.findById(301L)).thenReturn(stored);
        ObservationService service = service(observations);

        ObservationVO result = service.get(301L, user(42L));

        assertThat(result.workAreaId()).isEqualTo("8");
        assertThat(result.executionId()).isEqualTo("9");
        assertThat(result.siteId()).isEqualTo("10");
        assertThat(result.flightId()).isEqualTo("11");
        assertThat(result.identifyTaskId()).isEqualTo("12");
    }

    @Test
    void rejectsSubmitWithoutSampleOrTextEvidence() {
        ObservationMapper observations = mock(ObservationMapper.class);
        ObservationSampleMapper links = mock(ObservationSampleMapper.class);
        Observation stored = ownedObservation(301L, 42L, "DRAFT");
        stored.setProvisionalName(null);
        stored.setDescription(null);
        when(observations.findById(301L)).thenReturn(stored);
        when(links.listSampleIds(301L)).thenReturn(List.of());
        ObservationService service = new ObservationService(
                mock(SpeciesSampleMapper.class), observations, links);

        assertThatThrownBy(() -> service.submit(301L, user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertStatus(error, 400));
    }

    @Test
    void rejectsRepeatedSubmit() {
        ObservationMapper observations = mock(ObservationMapper.class);
        when(observations.findById(301L)).thenReturn(ownedObservation(301L, 42L, "SUBMITTED"));
        ObservationService service = service(observations);

        assertThatThrownBy(() -> service.submit(301L, user(42L)))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertStatus(error, 409));
    }

    @Test
    void batchDeleteReturnsPerItemResult() {
        ObservationMapper observations = mock(ObservationMapper.class);
        when(observations.findById(301L)).thenReturn(ownedObservation(301L, 42L, "DRAFT"));
        when(observations.softDelete(301L, 42L)).thenReturn(1);
        when(observations.findById(302L)).thenReturn(null);
        ObservationService service = service(observations);

        BatchDeleteResult result = service.batchDelete(
                new BatchIdsRequest(List.of("301", "302")), user(42L));

        assertThat(result.successCount()).isEqualTo(1);
        assertThat(result.failures()).singleElement().satisfies(failure -> {
            assertThat(failure.id()).isEqualTo("302");
            assertThat(failure.code()).isEqualTo("OBSERVATION_NOT_FOUND");
        });
    }

    @Test
    void listAppliesPaginationAndScope() {
        ObservationMapper observations = mock(ObservationMapper.class);
        when(observations.findPage(any(), anyLong())).thenReturn(List.of());
        when(observations.count(any())).thenReturn(0L);
        ObservationService service = service(observations);
        ObservationQuery query = new ObservationQuery();
        query.setPage("2");
        query.setPageSize("500");
        query.setOrganizationOnly("true");

        service.list(query, user(42L));

        verify(observations).findPage(any(), anyLong());
    }

    private ObservationService service(ObservationMapper observations) {
        return new ObservationService(
                mock(SpeciesSampleMapper.class), observations, mock(ObservationSampleMapper.class));
    }

    private void assertStatus(Throwable error, int status) {
        assertThat(((ApiException) error).getStatus().value()).isEqualTo(status);
    }

    private CurrentUser user(long id) {
        return new CurrentUser(id, 7L, Set.of("REGISTERED_USER"));
    }

    private SpeciesSample ownedSample(long id, long userId) {
        SpeciesSample sample = new SpeciesSample();
        sample.setId(id);
        sample.setCreatedBy(userId);
        sample.setOrganizationId(7L);
        sample.setVisibility("PRIVATE");
        sample.setReviewStatus("PENDING");
        return sample;
    }

    private Observation ownedObservation(long id, long userId, String status) {
        Observation observation = new Observation();
        observation.setId(id);
        observation.setRecorderId(userId);
        observation.setOrganizationId(7L);
        observation.setVisibility("PRIVATE");
        observation.setStatus(status);
        observation.setObservedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        observation.setHabitat("林地");
        observation.setLocationSource("MANUAL");
        observation.setCreatedAt(LocalDateTime.of(2026, 12, 1, 10, 0));
        return observation;
    }

    private CreateObservationRequest request() {
        CreateObservationRequest request = new CreateObservationRequest();
        request.setObservedAt("2026-12-01T10:00:00");
        request.setHabitat("林地");
        request.setLocationSource("MANUAL");
        request.setVisibility("PRIVATE");
        request.setSampleIds(List.of());
        return request;
    }

    private UpdateObservationRequest updateRequest() {
        UpdateObservationRequest request = new UpdateObservationRequest();
        request.setObservedAt("2026-12-01T10:00:00");
        request.setHabitat("林地");
        request.setLocationSource("MANUAL");
        request.setVisibility("PRIVATE");
        request.setSampleIds(List.of());
        return request;
    }
}
