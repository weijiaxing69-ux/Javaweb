package cn.edu.bjfu.senzhi.modules.recognition.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.edu.bjfu.senzhi.common.api.ApiExceptionHandler;
import cn.edu.bjfu.senzhi.common.api.PageResult;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUser;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUserProvider;
import cn.edu.bjfu.senzhi.modules.recognition.service.ObservationService;
import cn.edu.bjfu.senzhi.modules.recognition.vo.BatchDeleteResult;
import cn.edu.bjfu.senzhi.modules.recognition.vo.ObservationVO;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = ObservationController.class, properties = "senzhi.recognition.enabled=true")
@Import(ApiExceptionHandler.class)
class ObservationControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    ObservationService observationService;

    @MockitoBean
    CurrentUserProvider currentUserProvider;

    @BeforeEach
    void user() {
        given(currentUserProvider.currentUser()).willReturn(new CurrentUser(42L, 7L, Set.of("REGISTERED_USER")));
    }

    @Test
    void listsObservations() throws Exception {
        given(observationService.list(any(), any())).willReturn(new PageResult<>(List.of(observation()), 1, 1, 20));

        mockMvc.perform(get("/api/recognition/observations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].observationId").value("301"));
    }

    @Test
    void createsAndSubmitsObservation() throws Exception {
        given(observationService.create(any(), any())).willReturn(observation());
        given(observationService.submit(eq(301L), any())).willReturn(
                new ObservationVO("301", "101", null, LocalDateTime.of(2026, 12, 1, 10, 0),
                        "林地", null, null, null, null, "MANUAL", null,
                        null, null, null, null, null,
                        "PRIVATE", "SUBMITTED", List.of("81"), LocalDateTime.now()));

        mockMvc.perform(post("/api/recognition/observations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"observedAt":"2026-12-01T10:00:00","habitat":"林地",
                                 "locationSource":"MANUAL","visibility":"PRIVATE","sampleIds":["81"]}
                                """))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/recognition/observations/301/submit"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SUBMITTED"));
    }

    @Test
    void exposesDetailUpdateDeleteAndBatchRoutes() throws Exception {
        given(observationService.get(eq(301L), any())).willReturn(observation());
        given(observationService.update(anyLong(), any(), any())).willReturn(observation());
        given(observationService.batchDelete(any(), any())).willReturn(new BatchDeleteResult(0, List.of()));

        mockMvc.perform(get("/api/recognition/observations/301")).andExpect(status().isOk());
        mockMvc.perform(patch("/api/recognition/observations/301")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"habitat\":\"林地\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/recognition/observations/301")).andExpect(status().isOk());
        mockMvc.perform(post("/api/recognition/observations/batch-delete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[\"301\"]}"))
                .andExpect(status().isOk());
    }

    private ObservationVO observation() {
        return new ObservationVO(
                "301", "101", null, LocalDateTime.of(2026, 12, 1, 10, 0),
                "林地", null, null, null, null, "MANUAL", null,
                null, null, null, null, null,
                "PRIVATE", "DRAFT", List.of("81"), LocalDateTime.now());
    }
}
