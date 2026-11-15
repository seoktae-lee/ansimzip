package kr.ansimzip.easy.client;

import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * 키는 {@code ansimzip.gemini.*}(값은 환경변수 {@code GEMINI_API_KEY} · {@code GEMINI_MODEL}).
 *
 * <p>키가 없으면 로컬은 연습용 답({@link FakeEasyAiClient}), 배포({@code prod})는 {@code 502 LLM_FAILED}. 배포에서 가짜
 * 답이 진짜처럼 보이면 안 된다.
 */
@Configuration
public class EasyAiClientConfig {

    private static final Logger log = LoggerFactory.getLogger(EasyAiClientConfig.class);

    @Bean
    EasyAiClient easyAiClient(
            @Value("${ansimzip.gemini.api-key:}") String key,
            @Value("${ansimzip.gemini.model:}") String model,
            Environment environment) {
        if (!key.isBlank() && !model.isBlank()) {
            return new GeminiEasyAiClient(key, model);
        }
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            log.warn("GEMINI_API_KEY 또는 GEMINI_MODEL 없음 → 쉬운 말은 LLM_FAILED 로 응답한다");
            return (system, user) -> {
                throw new ApiException(ErrorCode.LLM_FAILED, "GEMINI_API_KEY 없음");
            };
        }
        log.info("GEMINI_API_KEY 없음 → 쉬운 말은 연습용 답(FakeEasyAiClient)을 쓴다");
        return new FakeEasyAiClient();
    }
}
