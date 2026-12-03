package vn.rikkei.libra.ai;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import vn.rikkei.libra.common.BusinessException;

/**
 * Client gọi API Chat Completions kiểu OpenAI bằng java.net.http.HttpClient.
 * Hỗ trợ timeout, retry 1 lần khi HTTP 429 (tôn trọng Retry-After tối đa 3 giây) và ẩn hoàn toàn API key.
 */
@Component
public class LlmClient {

    private static final Logger log = LoggerFactory.getLogger(LlmClient.class);
    private static final long MAX_RETRY_AFTER_SECONDS = 3L;
    private static final long DEFAULT_RETRY_AFTER_SECONDS = 1L;

    private final LlmProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;
    private final Duration requestTimeout;

    public LlmClient(LlmProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        long timeoutSecs = Math.max(1L, properties.getTimeoutSeconds());
        this.requestTimeout = Duration.ofSeconds(timeoutSecs);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(this.requestTimeout)
                .build();
    }

    /**
     * Gửi yêu cầu chat completions tới LLM và trả về nội dung văn bản ở choices[0].message.content.
     *
     * @throws LlmBadOutputException nếu phản hồi 2xx không chứa choices[0].message.content hợp lệ
     * @throws BusinessException     với mã 503 AI_UNAVAILABLE nếu thiếu key, lỗi mạng, timeout hoặc HTTP 4xx/5xx
     */
    public String chat(String systemPrompt, String userPrompt) {
        String apiKey = properties.getApiKey();
        if (apiKey == null || apiKey.isBlank()) {
            throw unavailable("Dịch vụ AI chưa được cấu hình khoá API");
        }
        String baseUrl = properties.normalizedBaseUrl();
        if (baseUrl.isBlank()) {
            throw unavailable("Dịch vụ AI chưa được cấu hình địa chỉ");
        }

        String requestBody = serializePayload(systemPrompt, userPrompt);
        HttpRequest request = buildRequest(baseUrl + "/chat/completions", apiKey.trim(), requestBody);

        HttpResponse<String> response = sendWithRateLimitRetry(request);
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            log.warn("LLM trả về HTTP {}", response.statusCode());
            throw unavailable("Dịch vụ AI tạm thời không khả dụng");
        }

        return extractAssistantContent(response.body());
    }

    private String serializePayload(String systemPrompt, String userPrompt) {
        Map<String, Object> payload = Map.of(
                "model", properties.getModel(),
                "temperature", 0.2,
                "response_format", Map.of("type", "json_object"),
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)));
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw unavailable("Không thể tạo yêu cầu tới dịch vụ AI");
        }
    }

    private HttpRequest buildRequest(String endpoint, String apiKey, String requestBody) {
        try {
            return HttpRequest.newBuilder()
                    .uri(URI.create(endpoint))
                    .timeout(requestTimeout)
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody, StandardCharsets.UTF_8))
                    .build();
        } catch (IllegalArgumentException ex) {
            throw unavailable("Địa chỉ dịch vụ AI không hợp lệ");
        }
    }

    private HttpResponse<String> sendWithRateLimitRetry(HttpRequest request) {
        HttpResponse<String> response = sendOnce(request);
        if (response.statusCode() != 429) {
            return response;
        }
        long waitSeconds = parseRetryAfterSeconds(response);
        if (waitSeconds > 0) {
            try {
                Thread.sleep(waitSeconds * 1000L);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw unavailable("Yêu cầu tới dịch vụ AI bị gián đoạn");
            }
        }
        return sendOnce(request);
    }

    private HttpResponse<String> sendOnce(HttpRequest request) {
        try {
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (HttpTimeoutException ex) {
            log.warn("Hết thời gian chờ LLM ({}s)", requestTimeout.toSeconds());
            throw unavailable("Dịch vụ AI phản hồi quá chậm");
        } catch (IOException ex) {
            log.warn("Lỗi kết nối tới LLM: {}", ex.getClass().getSimpleName());
            throw unavailable("Không thể kết nối tới dịch vụ AI");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw unavailable("Yêu cầu tới dịch vụ AI bị gián đoạn");
        }
    }

    private long parseRetryAfterSeconds(HttpResponse<String> response) {
        return response.headers().firstValue("Retry-After")
                .map(String::trim)
                .map(val -> {
                    try {
                        long seconds = Long.parseLong(val);
                        return Math.min(MAX_RETRY_AFTER_SECONDS, Math.max(0L, seconds));
                    } catch (NumberFormatException ex) {
                        return DEFAULT_RETRY_AFTER_SECONDS;
                    }
                })
                .orElse(DEFAULT_RETRY_AFTER_SECONDS);
    }

    private String extractAssistantContent(String body) {
        if (body == null || body.isBlank()) {
            throw new LlmBadOutputException("Phản hồi từ dịch vụ AI bị rỗng");
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.isEmpty()) {
                throw new LlmBadOutputException("Phản hồi AI thiếu trường choices");
            }
            JsonNode contentNode = choices.get(0).path("message").path("content");
            if (!contentNode.isTextual() || contentNode.asText().isBlank()) {
                throw new LlmBadOutputException("Phản hồi AI thiếu nội dung message.content");
            }
            return contentNode.asText();
        } catch (JsonProcessingException ex) {
            throw new LlmBadOutputException("Phản hồi từ dịch vụ AI không phải JSON hợp lệ");
        }
    }

    private BusinessException unavailable(String message) {
        return new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, "AI_UNAVAILABLE", message);
    }

    static class LlmBadOutputException extends RuntimeException {
        LlmBadOutputException(String message) {
            super(message);
        }
    }
}
