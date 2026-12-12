package cn.edu.bjfu.senzhi.modules.recognition.controller;

import cn.edu.bjfu.senzhi.common.api.ApiResponse;
import cn.edu.bjfu.senzhi.common.security.LoginUserSupport;
import cn.edu.bjfu.senzhi.modules.identity.entity.User;
import cn.edu.bjfu.senzhi.modules.recognition.service.RecognitionService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 需要有效登录 Session 的图像与音频识别接口。 */
@RestController
@RequestMapping("/api/recognition")
public class ImageRecognitionController {

    private final LoginUserSupport loginUserSupport;
    private final RecognitionService recognitionService;

    public ImageRecognitionController(
            LoginUserSupport loginUserSupport,
            RecognitionService recognitionService) {
        this.loginUserSupport = loginUserSupport;
        this.recognitionService = recognitionService;
    }

    @PostMapping(value = "/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<java.util.Map<String, Object>> recognizeImage(
            @RequestParam("image") MultipartFile image,
            @RequestParam("scene") String requestedScene,
            HttpServletRequest request) {
        User user = loginUserSupport.requireLogin(request);
        return ApiResponse.ok(
                recognitionService.recognizeImage(user.getId(), image, requestedScene));
    }

    @PostMapping(value = "/audio", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<java.util.Map<String, Object>> recognizeAudio(
            @RequestParam("audio") MultipartFile audio, HttpServletRequest request) {
        User user = loginUserSupport.requireLogin(request);
        return ApiResponse.ok(recognitionService.recognizeAudio(user.getId(), audio));
    }

    @GetMapping("/tasks")
    public ApiResponse<List<java.util.Map<String, Object>>> getMyTasks(HttpServletRequest request) {
        User user = loginUserSupport.requireLogin(request);
        return ApiResponse.ok(recognitionService.findMyRecentTasks(user.getId()));
    }

    @GetMapping("/tasks/{taskId}")
    public ApiResponse<java.util.Map<String, Object>> getMyTask(
            @PathVariable Long taskId,
            HttpServletRequest request) {
        User user = loginUserSupport.requireLogin(request);
        return ApiResponse.ok(recognitionService.findMyTask(user.getId(), taskId));
    }
}
