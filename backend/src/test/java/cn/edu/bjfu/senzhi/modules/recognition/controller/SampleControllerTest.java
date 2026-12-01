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
import cn.edu.bjfu.senzhi.modules.recognition.service.SampleService;
import cn.edu.bjfu.senzhi.modules.recognition.vo.BatchDeleteResult;
import cn.edu.bjfu.senzhi.modules.recognition.vo.SampleVO;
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

@WebMvcTest(controllers = SampleController.class, properties = "senzhi.recognition.enabled=true")
@Import(ApiExceptionHandler.class)
class SampleControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    SampleService sampleService;

    @MockitoBean
    CurrentUserProvider currentUserProvider;

    @BeforeEach
    void user() {
        given(currentUserProvider.currentUser()).willReturn(new CurrentUser(42L, 7L, Set.of("REGISTERED_USER")));
    }

    @Test
    void listsSamplesWithStringIds() throws Exception {
        given(sampleService.list(any(), any())).willReturn(
                new PageResult<>(List.of(sample()), 1, 1, 20));

        mockMvc.perform(get("/api/recognition/samples"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].sampleId").value("81"));
    }

    @Test
    void createsSample() throws Exception {
        given(sampleService.create(any(), any())).willReturn(sample());

        mockMvc.perform(post("/api/recognition/samples")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fileId\":\"5\",\"speciesId\":\"101\",\"visibility\":\"PRIVATE\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sampleId").value("81"));
    }

    @Test
    void exposesDetailUpdateDeleteAndBatchRoutes() throws Exception {
        given(sampleService.get(eq(81L), any())).willReturn(sample());
        given(sampleService.update(anyLong(), any(), any())).willReturn(sample());
        given(sampleService.batchDelete(any(), any())).willReturn(new BatchDeleteResult(0, List.of()));

        mockMvc.perform(get("/api/recognition/samples/81")).andExpect(status().isOk());
        mockMvc.perform(patch("/api/recognition/samples/81")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"visibility\":\"PRIVATE\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/api/recognition/samples/81")).andExpect(status().isOk());
        mockMvc.perform(post("/api/recognition/samples/batch-delete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ids\":[\"81\"]}"))
                .andExpect(status().isOk());
    }

    private SampleVO sample() {
        return new SampleVO(
                "81", "5", "IMAGE", "101", null, "PENDING", "PRIVATE",
                null, LocalDateTime.of(2026, 12, 1, 12, 0),
                "/api/recognition/files/5/content");
    }
}
