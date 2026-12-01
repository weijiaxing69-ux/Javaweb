package cn.edu.bjfu.senzhi.modules.recognition.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import cn.edu.bjfu.senzhi.common.api.ApiExceptionHandler;
import cn.edu.bjfu.senzhi.modules.recognition.security.CurrentUserProvider;
import cn.edu.bjfu.senzhi.modules.recognition.storage.FileStorageService;
import cn.edu.bjfu.senzhi.modules.recognition.vo.FileInfoVO;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@WebMvcTest(FileController.class)
@Import(ApiExceptionHandler.class)
class FileControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    FileStorageService fileStorageService;

    @MockitoBean
    CurrentUserProvider currentUserProvider;

    @Test
    void acceptsMultipartFieldNamedFile() throws Exception {
        given(fileStorageService.upload(any(), any())).willReturn(
                new FileInfoVO("501", "tree.png", "image/png", "IMAGE", 10L,
                        "a".repeat(64), LocalDateTime.of(2026, 12, 1, 12, 0)));
        MockMultipartFile file = new MockMultipartFile("file", "tree.png", "image/png", new byte[] {1});

        mockMvc.perform(multipart("/api/recognition/files").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("OK"))
                .andExpect(jsonPath("$.data.fileId").value("501"));
    }
}
