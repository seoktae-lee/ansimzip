package kr.ansimzip.easy.client;

import static org.assertj.core.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GeminiEasyAiClientTest {
    HttpServer server;
    final AtomicReference<String> body = new AtomicReference<>();
    final AtomicReference<String> keyHeader = new AtomicReference<>();
    final AtomicReference<String> query = new AtomicReference<>();
    String answer;
    int status = 200;
    long delay;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/models/test:generateContent",
                exchange -> {
                    body.set(
                            new String(
                                    exchange.getRequestBody().readAllBytes(),
                                    StandardCharsets.UTF_8));
                    keyHeader.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
                    query.set(exchange.getRequestURI().getRawQuery());
                    try {
                        if (delay > 0) Thread.sleep(delay);
                        byte[] bytes = answer.getBytes(StandardCharsets.UTF_8);
                        exchange.sendResponseHeaders(status, bytes.length);
                        exchange.getResponseBody().write(bytes);
                    } catch (Exception ignored) {
                    } finally {
                        exchange.close();
                    }
                });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    EasyAiClient client(Duration timeout) {
        return new GeminiEasyAiClient(
                "test-private-key",
                URI.create(
                        "http://127.0.0.1:"
                                + server.getAddress().getPort()
                                + "/models/test:generateContent"),
                timeout);
    }

    static String candidate(String finishReason, String parts) {
        return """
                {"candidates":[{"finishReason":"%s","content":{"role":"model","parts":[%s]}}]}
                """
                .formatted(finishReason, parts);
    }

    @Test
    void 키는_헤더로_보내고_사용자_글은_가려서_보낸다() {
        answer = candidate("STOP", "{\"text\":\"잔금 날짜를 바꾸자는 뜻이에요\"}");

        String result = client(Duration.ofSeconds(5)).complete("지시문", "010-1234-5678 로 연락 주세요");

        assertThat(result).isEqualTo("잔금 날짜를 바꾸자는 뜻이에요");
        assertThat(keyHeader.get()).isEqualTo("test-private-key");
        assertThat(query.get()).isNull();
        assertThat(body.get()).contains("[전화]").doesNotContain("1234-5678");
        assertThat(body.get()).contains("\"systemInstruction\"").contains("지시문");
        assertThat(body.get()).contains("\"thinkingLevel\":\"minimal\"");
    }

    @Test
    void 생각_조각은_빼고_답만_이어_붙인다() {
        answer =
                candidate(
                        "STOP",
                        "{\"text\":\"속으로 생각\",\"thought\":true},{\"text\":\"첫째 \"},{\"text\":\"둘째\"}");

        assertThat(client(Duration.ofSeconds(5)).complete("s", "u")).isEqualTo("첫째 둘째");
    }

    @Test
    void 하루_한도_429만_따로_알리고_분당_한도는_LLM_FAILED() {
        status = 429;
        answer = quota("GenerateRequestsPerDayPerProjectPerModel-FreeTier");
        assertThatThrownBy(() -> client(Duration.ofSeconds(5)).complete("s", "u"))
                .isInstanceOf(EasyAiClient.QuotaExhaustedException.class);

        // 분당 한도로 그날 전체를 멈추면 안 된다
        for (String perMinute :
                new String[] {
                    quota("GenerateRequestsPerMinutePerProjectPerModel-FreeTier"),
                    "{\"error\":{\"code\":429,\"status\":\"RESOURCE_EXHAUSTED\"}}",
                    "not json"
                }) {
            answer = perMinute;
            assertThatThrownBy(() -> client(Duration.ofSeconds(5)).complete("s", "u"))
                    .isInstanceOfSatisfying(
                            ApiException.class,
                            e -> assertThat(e.getCode()).isEqualTo(ErrorCode.LLM_FAILED));
        }
    }

    static String quota(String quotaId) {
        return """
                {"error":{"code":429,"status":"RESOURCE_EXHAUSTED","details":[
                {"@type":"type.googleapis.com/google.rpc.QuotaFailure",
                 "violations":[{"quotaMetric":"m","quotaId":"%s","quotaValue":"500"}]}]}}
                """
                .formatted(quotaId);
    }

    @Test
    void 끝까지_못_쓴_답_안전_차단_서버_오류는_LLM_FAILED() {
        for (String bad :
                new String[] {
                    candidate("MAX_TOKENS", "{\"text\":\"잘린 답\"}"),
                    candidate("SAFETY", ""),
                    "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}",
                    candidate("STOP", "{\"text\":\"   \"}"),
                    "not json"
                }) {
            answer = bad;
            assertThatThrownBy(() -> client(Duration.ofSeconds(5)).complete("s", "u"))
                    .isInstanceOfSatisfying(
                            ApiException.class,
                            e -> assertThat(e.getCode()).isEqualTo(ErrorCode.LLM_FAILED))
                    .hasMessageNotContaining("잘린 답");
        }
        status = 500;
        answer = "{}";
        assertThatThrownBy(() -> client(Duration.ofSeconds(5)).complete("s", "u"))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.LLM_FAILED));
    }

    @Test
    void 시간을_넘기면_EXTERNAL_API_TIMEOUT() {
        delay = 1500;
        answer = candidate("STOP", "{\"text\":\"늦은 답\"}");

        assertThatThrownBy(() -> client(Duration.ofMillis(300)).complete("s", "u"))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.EXTERNAL_API_TIMEOUT));
    }
}
