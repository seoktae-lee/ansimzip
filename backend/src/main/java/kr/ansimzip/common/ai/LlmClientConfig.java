package kr.ansimzip.common.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

@Configuration
public class LlmClientConfig {

    private static final Logger log = LoggerFactory.getLogger(LlmClientConfig.class);

    @Bean
    public LlmClient llmClient(
            @Value("${ansimzip.llm.api-key:}") String apiKey,
            @Value("${ansimzip.llm.model}") String model,
            JsonMapper jsonMapper) {
        if (apiKey.isBlank()) {
            log.info("ANTHROPIC_API_KEY 없음 → 가짜 LLM(FakeLlmClient)을 쓴다");
            return new FakeLlmClient(jsonMapper);
        }
        return new ClaudeLlmClient(apiKey, model);
    }
}
