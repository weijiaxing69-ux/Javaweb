package cn.edu.bjfu.senzhi.integration.audio;

import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

/** 本机真实 BirdNET 模型服务，不向百度图像接口发送声音。 */
@Component
public class BirdNetClient {
    private final RestClient client;
    private final String baseUrl;

    public BirdNetClient(RestClient.Builder builder,
            @Value("${senzhi.integration.audio.base-url:http://127.0.0.1:8091}") String baseUrl) {
        this.baseUrl = baseUrl;
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(120));
        client = builder.requestFactory(factory).build();
    }

    public JsonNode recognize(byte[] audio) {
        try {
            JsonNode result = client.post().uri(baseUrl + "/recognize")
                    .contentType(MediaType.APPLICATION_OCTET_STREAM).body(audio)
                    .retrieve().body(JsonNode.class);
            if (result == null || !result.path("result").isArray()) {
                throw new IllegalStateException("Invalid BirdNET response");
            }
            return result;
        } catch (RuntimeException failure) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
                    "声音识别失败：请确认本机 BirdNET 服务已启动，音频为 3 至 60 秒的 WAV、FLAC 或 MP3");
        }
    }
}
