package cn.edu.bjfu.senzhi.integration.image;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

/** 百度图像组合识别 API 适配器。密钥只从本机环境配置读取。 */
@Component
public class BaiduImageRecognitionClient {

    private static final String TOKEN_URL = "https://aip.baidubce.com/oauth/2.0/token";
    private static final String COMBINATION_URL =
            "https://aip.baidubce.com/api/v1/solution/direct/imagerecognition/combination";

    private final RestClient restClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String secretKey;
    private volatile CachedToken cachedToken;

    public BaiduImageRecognitionClient(
            RestClient.Builder builder,
            ObjectMapper objectMapper,
            @Value("${senzhi.integration.image.baidu.api-key:}") String apiKey,
            @Value("${senzhi.integration.image.baidu.secret-key:}") String secretKey) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(Duration.ofSeconds(20));

        this.restClient = builder
                .requestFactory(requestFactory)
                .build();
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.secretKey = secretKey;
    }

    /** 使用百度组合识别接口，返回供应商原始 JSON 供业务层映射和记录。 */
    public JsonNode recognize(byte[] imageBytes, String scene) {
        String accessToken = accessToken();
        Map<String, Object> payload = Map.of(
                "image", Base64.getEncoder().encodeToString(imageBytes),
                "scenes", List.of(scene));
        String url = UriComponentsBuilder.fromUriString(COMBINATION_URL)
                .queryParam("access_token", accessToken)
                .build()
                .encode()
                .toUriString();

        String responseBody;
        try {
            responseBody = restClient.post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    // 百度组合识别接口有时将 JSON 标为 text/plain；StringHttpMessageConverter
                    // 能读取该响应，再由 ObjectMapper 按内容解析，避免依赖其 Content-Type。
                    .body(String.class);
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "百度图像识别服务请求失败，请稍后重试");
        }

        if (responseBody == null || responseBody.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "百度图像识别服务返回了空响应");
        }
        JsonNode response;
        try {
            response = objectMapper.readTree(responseBody);
        } catch (Exception exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "百度图像识别服务返回了无法解析的响应");
        }
        if (response == null || response.isNull()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "百度图像识别服务返回了空响应");
        }
        if (response.hasNonNull("error_code")) {
            // 不将供应商响应、请求地址或令牌透传给浏览器。
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "百度图像识别服务未能处理该图片，请检查服务权限或图片格式");
        }
        return response;
    }

    private String accessToken() {
        if (apiKey.isBlank() || secretKey.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "图像识别服务尚未配置，请在本机设置百度 API 环境变量");
        }

        CachedToken current = cachedToken;
        if (current != null && current.expiresAt().isAfter(Instant.now().plusSeconds(60))) {
            return current.value();
        }

        synchronized (this) {
            current = cachedToken;
            if (current != null && current.expiresAt().isAfter(Instant.now().plusSeconds(60))) {
                return current.value();
            }

            String tokenUrl = UriComponentsBuilder.fromUriString(TOKEN_URL)
                    .queryParam("grant_type", "client_credentials")
                    .queryParam("client_id", apiKey)
                    .queryParam("client_secret", secretKey)
                    .build()
                    .encode()
                    .toUriString();

            JsonNode tokenResponse;
            try {
                tokenResponse = restClient.get()
                        .uri(tokenUrl)
                        .retrieve()
                        .body(JsonNode.class);
            } catch (RuntimeException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "无法连接百度图像识别认证服务");
            }

            if (tokenResponse == null
                    || tokenResponse.path("access_token").asText().isBlank()
                    || tokenResponse.path("expires_in").asLong(0) <= 0) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "百度图像识别认证失败，请检查本机配置的 API 凭证");
            }

            long lifetime = tokenResponse.path("expires_in").asLong();
            cachedToken = new CachedToken(
                    tokenResponse.path("access_token").asText(),
                    Instant.now().plusSeconds(lifetime));
            return cachedToken.value();
        }
    }

    private record CachedToken(String value, Instant expiresAt) {}
}
