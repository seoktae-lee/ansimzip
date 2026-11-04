package kr.ansimzip.price.service;

import java.time.Duration;
import java.time.YearMonth;
import java.util.List;
import java.util.function.Supplier;
import kr.ansimzip.price.client.TradeClient.Trade;
import kr.ansimzip.price.domain.HouseType;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * 실거래는 월 단위라 한 번 조회에 12번 호출한다 → {@code (종류, lawdCd, 연월)} 단위로 Redis 24시간 캐시 (API.md 8-9). 공개 거래 자료라
 * 개인정보가 없다. Redis 가 안 되면 캐시 없이 바로 부른다.
 */
@Component
public class TradeCache {

    private static final Duration TTL = Duration.ofHours(24);
    private static final TypeReference<List<Trade>> LIST = new TypeReference<>() {};

    private final StringRedisTemplate redis;
    private final JsonMapper json;

    public TradeCache(StringRedisTemplate redis, JsonMapper json) {
        this.redis = redis;
        this.json = json;
    }

    public List<Trade> get(
            HouseType type, String lawdCd, YearMonth month, Supplier<List<Trade>> load) {
        String key = "ansimzip:trade:%s:%s:%s".formatted(type, lawdCd, month);
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                return json.readValue(cached, LIST);
            }
        } catch (RuntimeException e) {
            return load.get();
        }
        List<Trade> fresh = load.get();
        try {
            redis.opsForValue().set(key, json.writeValueAsString(fresh), TTL);
        } catch (RuntimeException ignored) {
            // 캐시 저장 실패는 결과에 영향 없음
        }
        return fresh;
    }
}
