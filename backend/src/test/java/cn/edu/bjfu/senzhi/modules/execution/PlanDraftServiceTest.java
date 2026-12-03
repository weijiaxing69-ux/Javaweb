package cn.edu.bjfu.senzhi.modules.execution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import cn.edu.bjfu.senzhi.modules.execution.dto.PlanSiteDraftRequest;
import cn.edu.bjfu.senzhi.modules.execution.dto.SavePlanDraftRequest;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanDraftRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteRecord;
import cn.edu.bjfu.senzhi.modules.execution.entity.PlanSiteType;
import cn.edu.bjfu.senzhi.modules.execution.exception.PlanDraftException;
import cn.edu.bjfu.senzhi.modules.execution.mapper.PlanDraftMapper;
import cn.edu.bjfu.senzhi.modules.execution.port.PlanAccessPort;
import cn.edu.bjfu.senzhi.modules.execution.service.PlanDraftService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;

@ExtendWith(MockitoExtension.class)
class PlanDraftServiceTest {
    @Mock PlanDraftMapper mapper;
    @Mock PlanAccessPort access;
    @Mock ObjectProvider<PlanAccessPort> accessProvider;
    private PlanDraftService service;
    private final ObjectMapper json = new ObjectMapper();

    @BeforeEach void setUp() {
        when(accessProvider.getIfAvailable()).thenReturn(access);
        service = new PlanDraftService(mapper, accessProvider, json);
    }

    @Test void firstSaveCreatesDraftVersionAndPersistsSites() throws Exception {
        when(mapper.selectDraftByTaskId(1001L)).thenReturn(null);
        when(mapper.selectNextVersionNo(1001L)).thenReturn(3);
        doAnswer(invocation -> {
            PlanDraftRecord inserted = invocation.getArgument(0);
            inserted.setId(880L);
            return 1;
        }).when(mapper).insertDraft(any(PlanDraftRecord.class));
        when(mapper.selectDraftById(880L)).thenReturn(draftRow(880L, 1001L, 3, 1));
        when(mapper.selectSitesByPlanId(880L)).thenReturn(List.of(siteRow()));

        var saved = service.saveDraft("1001", request(0));

        assertThat(saved.taskId()).isEqualTo("1001");
        assertThat(saved.planId()).isEqualTo("880");
        assertThat(saved.versionNo()).isEqualTo(3);
        assertThat(saved.lockVersion()).isEqualTo(1);
        assertThat(saved.sites()).hasSize(1);
        assertThat(saved.sites().get(0).siteId()).isEqualTo("9901");
        verify(access).requireCanEditPlan("1001");
        verify(mapper).insertSite(any(PlanSiteRecord.class));
    }

    @Test void staleLockVersionFailsBeforeReplacingSites() {
        when(mapper.selectDraftByTaskId(1001L)).thenReturn(draftRow(880L, 1001L, 2, 4));

        assertThatThrownBy(() -> service.saveDraft("1001", request(3)))
                .isInstanceOf(PlanDraftException.class)
                .extracting(error -> ((PlanDraftException) error).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);

        verify(mapper, never()).updateDraftContent(any(), any(), any(), any(), any());
        verify(mapper, never()).deleteDraftSites(any());
    }

    @Test void optimisticUpdateConflictDoesNotDeleteSites() {
        when(mapper.selectDraftByTaskId(1001L)).thenReturn(draftRow(880L, 1001L, 2, 4));
        when(mapper.updateDraftContent(880L, 4, "{}", "{}", "{}")).thenReturn(0);

        assertThatThrownBy(() -> service.saveDraft("1001", request(4)))
                .isInstanceOf(PlanDraftException.class)
                .extracting(error -> ((PlanDraftException) error).getStatus())
                .isEqualTo(HttpStatus.CONFLICT);

        verify(mapper, never()).deleteDraftSites(any());
    }

    @Test void noAccessAdapterFailsClosed() {
        when(accessProvider.getIfAvailable()).thenReturn(null);
        service = new PlanDraftService(mapper, accessProvider, json);

        assertThatThrownBy(() -> service.getDraft("1001"))
                .isInstanceOf(PlanDraftException.class)
                .extracting(error -> ((PlanDraftException) error).getStatus())
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);

        verify(mapper, never()).selectDraftByTaskId(any());
    }

    private SavePlanDraftRequest request(int lockVersion) throws Exception {
        var geometry = json.readTree("{\"type\":\"Point\",\"coordinates\":[116.3,40.0]}");
        var site = new PlanSiteDraftRequest("P01", "North ridge", PlanSiteType.POINT, 0,
                geometry, true, new BigDecimal("50"), new BigDecimal("30"), 1, 0, null);
        return new SavePlanDraftRequest(lockVersion, json.readTree("{}"), json.readTree("{}"),
                json.readTree("{}"), List.of(site));
    }

    private PlanDraftRecord draftRow(long id, long taskId, int versionNo, int lockVersion) {
        var row = new PlanDraftRecord();
        row.setId(id);
        row.setTaskId(taskId);
        row.setStatus("DRAFT");
        row.setVersionNo(versionNo);
        row.setLockVersion(lockVersion);
        row.setAreaSnapshot("{}");
        row.setRequirements("{}");
        row.setTaskSnapshot("{}");
        row.setUpdatedAt(LocalDateTime.of(2026, 12, 2, 12, 0));
        return row;
    }

    private PlanSiteRecord siteRow() throws Exception {
        var row = new PlanSiteRecord();
        row.setId(9901L);
        row.setPlanId(880L);
        row.setCode("P01");
        row.setName("North ridge");
        row.setSiteType("POINT");
        row.setOrderNo(0);
        row.setGeometryJson("{\"type\":\"Point\",\"coordinates\":[116.3,40.0]}");
        row.setMustVisit(true);
        row.setArrivalRadiusM(new BigDecimal("50.00"));
        row.setMaxAccuracyM(new BigDecimal("30.00"));
        row.setMinPhotos(1);
        row.setMinAudio(0);
        return row;
    }
}
