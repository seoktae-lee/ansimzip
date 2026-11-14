package kr.ansimzip.easy.client;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.privacy.Masker;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Gemini {@code generateContent} 한 번 호출. 키는 URL 이 아니라 {@code x-goog-api-key} 헤더로 보낸다(접속 로그에 남지 않게).
 *
 * <p>공급자 예외 · 응답 본문은 로그나 예외 메시지에 담지 않는다(사용자 글이 섞임).
 */
public class GeminiEasyAiClient implements EasyAiClient {

    static final String BASE = "https://generativelanguage.googleapis.com/v1beta/models/";

    /** 생각(thinking) 토큰도 이 안에서 쓰므로 답(600자)보다 넉넉하게 */
    static final int MAX_OUTPUT_TOKENS = 2048;

    private final String key;
    private final URI endpoint;
    private final Duration timeout;
    private final HttpClient http;
    private final JsonMapper json = JsonMapper.builder().build();

    public GeminiEasyAiClient(String key, String model) {
        this(
                key,
                URI.create(
                        BASE
                                + URLEncoder.encode(model, StandardCharsets.UTF_8)
                                + ":generateContent"),
                Duration.ofSeconds(20));
    }

    GeminiEasyAiClient(String key, URI endpoint, Duration timeout) {
        this.key = key;
        this.endpoint = endpoint;
        this.timeout = timeout;
        this.http =
                HttpClient.newBuilder()
                        .connectTimeout(timeout)
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
    }

    @Override
    public String complete(String system, String user) {
        long start = System.nanoTime();
        try {
            Map<String, Object> body =
                    Map.of(
                            "systemInstruction",
                            Map.of("parts", List.of(Map.of("text", system))),
                            "contents",
                            List.of(
                                    Map.of(
                                            "role",
                                            "user",
                                            "parts",
                                            List.of(Map.of("text", Masker.mask(user))))),
                            "generationConfig",
                            Map.of(
                                    "maxOutputTokens",
                                    MAX_OUTPUT_TOKENS,
                                    "temperature",
                                    0.2,
                                    // 생각을 길게 하면 무료 등급에서 20초를 넘기는 일이 잦았다
                                    "thinkingConfig",
                                    Map.of("thinkingLevel", "minimal")));
            HttpResponse<String> response =
                    http.send(
                            HttpRequest.newBuilder(endpoint)
                                    .timeout(timeout)
                                    .header("x-goog-api-key", key)
                                    .header("Content-Type", "application/json")
                                    .POST(
                                            HttpRequest.BodyPublishers.ofString(
                                                    json.writeValueAsString(body),
                                                    StandardCharsets.UTF_8))
                                    .build(),
                            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (System.nanoTime() - start > timeout.toNanos()) throw timedOut();
            if (response.statusCode() == 429) throw new QuotaExhaustedException();
            if (response.statusCode() != 200 || response.body().length() > 1_000_000)
                throw failed();
            return text(json.readTree(response.body()));
        } catch (HttpTimeoutException e) {
            throw timedOut();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw failed();
        } catch (ApiException | QuotaExhaustedException e) {
            throw e;
        } catch (Exception e) {
            // 공급자 예외에는 요청 본문 · 헤더가 담길 수 있다
            throw failed();
        }
    }

    /** 첫 후보가 끝까지(STOP) 쓴 글만 받는다. 안전 차단 · 길이 초과로 끊긴 답은 실패 */
    private static String text(JsonNode root) {
        JsonNode candidate = root.path("candidates").path(0);
        if (!"STOP".equals(candidate.path("finishReason").asString())) throw failed();
        StringBuilder out = new StringBuilder();
        for (JsonNode part : candidate.path("content").path("parts")) {
            if (part.path("thought").asBoolean(false)) continue;
            if (part.path("text").isString()) out.append(part.path("text").asString());
        }
        String result = out.toString().strip();
        if (result.isEmpty()) throw failed();
        return result;
    }

    private static ApiException failed() {
        return new ApiException(ErrorCode.LLM_FAILED, "AI 응답을 확인하지 못했어요");
    }

    private static ApiException timedOut() {
        return new ApiException(ErrorCode.EXTERNAL_API_TIMEOUT);
    }
}
