package kr.ansimzip.common.ai;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LlmClientConfig {

    @Bean
    public LlmClient llmClient(
            @Value("${ansimzip.llm.api-key:}") String apiKey,
            @Value("${ansimzip.llm.model:}") String model) {
        return new OpenAiLlmClient(apiKey, model);
    }
}
