package kr.ansimzip.common.address;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AddressClientConfig {

    private static final Logger log = LoggerFactory.getLogger(AddressClientConfig.class);

    @Bean
    public JusoClient jusoClient(@Value("${ansimzip.juso.api-key:}") String apiKey) {
        if (apiKey.isBlank()) {
            log.info("JUSO_API_KEY 없음 → 가짜 주소 검색(FakeJusoClient)을 쓴다");
            return new FakeJusoClient();
        }
        return new JusoApiClient(apiKey);
    }
}
