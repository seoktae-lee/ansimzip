package kr.ansimzip.price.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 공시가격 · 실거래 클라이언트. 키는 {@code application.yml} 의 {@code ansimzip.vworld.*} · {@code
 * ansimzip.data-go-kr.*} (값은 환경변수)로 받는다.
 *
 * <p>키가 없으면 가짜 값을 보여 주지 않는다: 공시가격은 {@code UNAVAILABLE}, 실거래는 502. 가짜 숫자가 진짜처럼 보이면 안 되는 화면이라서(가격 추정
 * 금지).
 */
@Configuration
public class PriceClientConfig {

    private static final Logger log = LoggerFactory.getLogger(PriceClientConfig.class);

    @Bean
    VworldPriceClient vworldPriceClient(
            @Value("${ansimzip.vworld.api-key:}") String key,
            @Value("${ansimzip.vworld.domain:}") String domain) {
        if (key.isBlank()) {
            log.warn("VWORLD_API_KEY 없음 → 공시가격은 UNAVAILABLE 로 응답한다");
            return (pnu, dong, ho) -> VworldPriceClient.Result.unavailable();
        }
        return new VworldApiClient(key, domain.isBlank() ? "localhost" : domain);
    }

    @Bean
    TradeClient tradeClient(@Value("${ansimzip.data-go-kr.api-key:}") String key) {
        if (key.isBlank()) {
            log.warn("DATA_GO_KR_API_KEY 없음 → 실거래 조회는 502 로 응답한다");
            return (type, lawdCd, month) -> {
                throw new TradeUnavailableException("DATA_GO_KR_API_KEY 없음");
            };
        }
        return new MolitTradeClient(key);
    }
}
