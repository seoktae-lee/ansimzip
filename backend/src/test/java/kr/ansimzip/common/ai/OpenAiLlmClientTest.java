package kr.ansimzip.common.ai;

import static org.assertj.core.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import kr.ansimzip.common.error.*;
import org.junit.jupiter.api.*;
import tools.jackson.databind.json.JsonMapper;

class OpenAiLlmClientTest {
    HttpServer server;
    final JsonMapper json = JsonMapper.builder().build();
    final AtomicReference<String> body = new AtomicReference<>();
    String answer;
    int status = 200;
    long delay;

    public record Row(
            @NotNull @Pattern(regexp = "^[0-9]{4}-[0-9]{2}-[0-9]{2}$") String date, String time) {}

    public record Rows(@Size(max = 3) List<Row> candidates) {}

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(
                "/responses",
                exchange -> {
                    body.set(
                            new String(
                                    exchange.getRequestBody().readAllBytes(),
                                    StandardCharsets.UTF_8));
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

    OpenAiLlmClient client(Duration timeout) {
        return new OpenAiLlmClient(
                "test-private-key",
                "test-model",
                URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/responses"),
                timeout);
    }

    String completed(String text) {
        return json.writeValueAsString(
                Map.of(
                        "status",
                        "completed",
                        "output",
                        List.of(
                                Map.of(
                                        "type",
                                        "message",
                                        "status",
                                        "completed",
                                        "role",
                                        "assistant",
                                        "content",
                                        List.of(Map.of("type", "output_text", "text", text))))));
    }

    @Test
    void sendsStrictSchemaAndMaskedInputWithoutProviderStorage() {
        answer = completed("{\"candidates\":[{\"date\":\"2026-11-28\",\"time\":null}]}");
        var result =
                client(Duration.ofSeconds(2))
                        .completeJson(
                                LlmPrompt.of("fixed", "[김안심] +82 10-1234-5678 잔금 2026-11-28"),
                                Rows.class);
        assertThat(result.candidates()).containsExactly(new Row("2026-11-28", null));
        var sent = json.readTree(body.get());
        assertThat(sent.path("store").asBoolean()).isFalse();
        assertThat(sent.path("background").asBoolean()).isFalse();
        assertThat(sent.path("text").path("format").path("strict").asBoolean()).isTrue();
        assertThat(
                        sent.path("text")
                                .path("format")
                                .path("schema")
                                .path("additionalProperties")
                                .asBoolean())
                .isFalse();
        assertThat(body.get())
                .doesNotContain("김안심", "1234-5678")
                .contains("[참여자]", "[전화]", "2026-11-28");
        var array =
                sent.path("text")
                        .path("format")
                        .path("schema")
                        .path("properties")
                        .path("candidates");
        assertThat(array.path("maxItems").asInt()).isEqualTo(3);
        var date = array.path("items").path("properties").path("date");
        assertThat(date.path("type").asString()).isEqualTo("string");
        assertThat(date.path("pattern").asString()).isEqualTo("^[0-9]{4}-[0-9]{2}-[0-9]{2}$");
    }

    @Test
    void refusesIncompleteRefusalAndUnexpectedContent() {
        for (String response :
                List.of(
                        "{\"status\":\"incomplete\",\"output\":[]}",
                        "{\"status\":\"completed\",\"output\":[{\"type\":\"message\",\"status\":\"completed\",\"role\":\"assistant\",\"content\":[{\"type\":\"refusal\",\"refusal\":\"private\"}]}]}",
                        "{\"status\":\"completed\",\"output\":[]}",
                        "not-json")) {
            answer = response;
            assertThatThrownBy(
                            () ->
                                    client(Duration.ofSeconds(2))
                                            .complete(LlmPrompt.of("fixed", "text")))
                    .isInstanceOfSatisfying(
                            ApiException.class,
                            e -> {
                                assertThat(e.getCode()).isEqualTo(ErrorCode.LLM_FAILED);
                                assertThat(e.getCause()).isNull();
                            });
        }
    }

    @Test
    void rejectsCoercionMissingAndExtraFields() {
        for (String text :
                List.of(
                        "{\"candidates\":null}",
                        "{}",
                        "{\"candidates\":[{\"date\":null,\"time\":null}]}",
                        "{\"candidates\":[{\"date\":\"null\",\"time\":null}]}",
                        "{\"candidates\":[],\"extra\":1}",
                        "{\"candidates\":[{\"date\":123,\"time\":null}]}",
                        "{\"candidates\":[{\"date\":\"2026-11-28\"}]}")) {
            answer = completed(text);
            assertThatThrownBy(
                            () ->
                                    client(Duration.ofSeconds(2))
                                            .completeJson(
                                                    LlmPrompt.of("fixed", "text"), Rows.class))
                    .isInstanceOf(ApiException.class);
        }
    }

    @Test
    void errorsNeverCarryProviderBodyKeyOrCause() {
        for (int code : List.of(401, 429, 500, 302)) {
            status = code;
            answer = "test-private-key confidential message";
            assertThatThrownBy(
                            () ->
                                    client(Duration.ofSeconds(2))
                                            .complete(LlmPrompt.of("fixed", "text")))
                    .isInstanceOfSatisfying(
                            ApiException.class,
                            e -> {
                                assertThat(e.getMessage())
                                        .doesNotContain("test-private-key", "confidential");
                                assertThat(e.getCause()).isNull();
                            });
        }
    }

    @Test
    void timeoutDoesNotRetry() {
        answer = completed("ok");
        delay = 250;
        assertThatThrownBy(
                        () -> client(Duration.ofMillis(30)).complete(LlmPrompt.of("fixed", "text")))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.EXTERNAL_API_TIMEOUT));
    }

    @Test
    void unconfiguredDoesNotPretendSuccess() {
        assertThatThrownBy(
                        () -> new OpenAiLlmClient("", "").complete(LlmPrompt.of("fixed", "text")))
                .isInstanceOf(ApiException.class);
        assertThat(body.get()).isNull();
    }
}
