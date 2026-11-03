package kr.ansimzip.landlord.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

@Configuration
public class DefaulterListClientConfig {

    private static final Logger log = LoggerFactory.getLogger(DefaulterListClientConfig.class);

    @Bean
    public DefaulterListClient defaulterListClient(
            @Value("${ansimzip.hug.api-key:}") String apiKey, Environment environment) {
        if (!apiKey.isBlank()) {
            return new HugDefaulterListClient(apiKey);
        }
        // 배포에서 키가 빠졌을 때 가짜 명단으로 "명단에 없음"을 보여주면 안 된다
        if (environment.acceptsProfiles(Profiles.of("prod"))) {
            log.warn("HUG_API_KEY 없음 → 명단 조회가 UNAVAILABLE 로 응답한다");
            return () -> {
                throw new DefaulterListUnavailableException("HUG_API_KEY 없음");
            };
        }
        log.info("HUG_API_KEY 없음 → 가짜 명단(FakeDefaulterListClient)을 쓴다");
        return new FakeDefaulterListClient();
    }
}
