package kr.ansimzip.common.ai;

import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.StopReason;
import com.anthropic.models.messages.StructuredMessage;
import com.anthropic.models.messages.StructuredMessageCreateParams;
import java.io.InterruptedIOException;
import java.time.Duration;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.privacy.Masker;

/** Claude API (Anthropic Java SDK). */
public class ClaudeLlmClient implements LlmClient {

    /** API.md 2-1: LLM 타임아웃 20초. 재시도하면 20초를 넘기므로 재시도는 끈다. */
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    /** 안전 분류기가 요청을 거절(stop_reason=refusal)하면 서버가 다른 모델로 다시 돌린다. 등기부·임대차 용어가 오탐될 수 있어서 켜 둔다. */
    private static final String FALLBACK_BETA = "server-side-fallback-2026-07-01";

    private final AnthropicClient client;
    private final String model;

    public ClaudeLlmClient(String apiKey, String model) {
        this.client =
                AnthropicOkHttpClient.builder()
                        .apiKey(apiKey)
                        .timeout(TIMEOUT)
                        .maxRetries(0)
                        .build();
        this.model = model;
    }

    @Override
    public String complete(LlmPrompt prompt) {
        Message message = call(() -> client.messages().create(baseParams(prompt).build()));
        checkStop(message.stopReason().orElse(null));
        return message.content().stream()
                .flatMap(block -> block.text().stream())
                .map(text -> text.text())
                .collect(Collectors.joining());
    }

    @Override
    public <T> T completeJson(LlmPrompt prompt, Class<T> type) {
        StructuredMessageCreateParams<T> params = baseParams(prompt).outputConfig(type).build();
        StructuredMessage<T> message = call(() -> client.messages().create(params));
        checkStop(message.stopReason().orElse(null));
        return message.content().stream()
                .flatMap(block -> block.text().stream())
                .map(text -> text.text())
                .findFirst()
                .orElseThrow(() -> new ApiException(ErrorCode.LLM_FAILED, "구조화 응답이 비었다"));
    }

    private MessageCreateParams.Builder baseParams(LlmPrompt prompt) {
        return MessageCreateParams.builder()
                .model(model)
                .maxTokens(prompt.maxTokens())
                .system(prompt.system())
                .addUserMessage(Masker.mask(prompt.user()))
                .putAdditionalHeader("anthropic-beta", FALLBACK_BETA)
                .putAdditionalBodyProperty("fallbacks", JsonValue.from("default"));
    }

    private static void checkStop(StopReason stopReason) {
        if (StopReason.REFUSAL.equals(stopReason)) {
            throw new ApiException(ErrorCode.LLM_FAILED, "LLM 이 요청을 거절했다");
        }
        if (StopReason.MAX_TOKENS.equals(stopReason)) {
            throw new ApiException(ErrorCode.LLM_FAILED, "LLM 출력이 max_tokens 에서 잘렸다");
        }
    }

    private static <R> R call(Supplier<R> request) {
        try {
            return request.get();
        } catch (AnthropicIoException e) {
            boolean timeout = e.getCause() instanceof InterruptedIOException;
            throw new ApiException(
                    timeout ? ErrorCode.EXTERNAL_API_TIMEOUT : ErrorCode.LLM_FAILED,
                    "Claude API 연결 실패",
                    e);
        } catch (AnthropicException e) {
            throw new ApiException(ErrorCode.LLM_FAILED, "Claude API 오류", e);
        }
    }
}
