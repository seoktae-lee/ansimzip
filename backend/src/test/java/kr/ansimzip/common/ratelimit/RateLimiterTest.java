package kr.ansimzip.common.ratelimit;

import static org.assertj.core.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.time.ClockConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

/** 실제 Redis 에서 센다. 바구니 이름을 테스트마다 새로 만들어 실제 llm 키와 겹치지 않는다. */
@SpringBootTest
class RateLimiterTest {

    @Autowired StringRedisTemplate redis;

    /** 한국 시간 2026-11-14 23:59. 1분 뒤면 다음 날 */
    final Instant beforeMidnight = Instant.parse("2026-11-14T14:59:00Z");

    final String bucket = "test-" + UUID.randomUUID();

    @BeforeEach
    @AfterEach
    void clean() {
        var keys = redis.keys("ratelimit:" + bucket + ":*");
        if (keys != null && !keys.isEmpty()) redis.delete(keys);
    }

    RateLimiter limiter(Instant now, int perHour, int dailyTotal) {
        return new RateLimiter(redis, Clock.fixed(now, ClockConfig.SEOUL), perHour, dailyTotal);
    }

    static void assertCode(Runnable call, ErrorCode code) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.getCode()).isEqualTo(code));
    }

    @Test
    void 계정을_여러_개_써도_서비스_전체_하루_상한에서_AI_QUOTA_EXCEEDED() {
        RateLimiter today = limiter(beforeMidnight, 30, 3);

        today.check(bucket, "user:1");
        today.check(bucket, "user:2");
        today.check(bucket, "user:3");
        assertCode(() -> today.check(bucket, "user:4"), ErrorCode.AI_QUOTA_EXCEEDED);
        assertCode(() -> today.check(bucket, "user:1"), ErrorCode.AI_QUOTA_EXCEEDED);
    }

    @Test
    void 전체_상한은_한국_자정에_다시_채워진다() {
        limiter(beforeMidnight, 30, 1).check(bucket, "user:1");
        assertCode(
                () -> limiter(beforeMidnight, 30, 1).check(bucket, "user:2"),
                ErrorCode.AI_QUOTA_EXCEEDED);

        // 1분 뒤 = 한국 날짜 2026-11-15. UTC 날짜(11-14)로 셌다면 여기서 막힌다
        limiter(beforeMidnight.plusSeconds(60), 30, 1).check(bucket, "user:2");
        assertThat(
                        redis.opsForValue()
                                .get(RateLimiter.totalKey(bucket, LocalDate.of(2026, 11, 15))))
                .isEqualTo("1");
    }

    @Test
    void 사람당_시간_한도에_걸린_요청은_전체_횟수에_넣지_않는다() {
        RateLimiter today = limiter(beforeMidnight, 2, 3);

        today.check(bucket, "user:1");
        today.check(bucket, "user:1");
        assertCode(() -> today.check(bucket, "user:1"), ErrorCode.RATE_LIMITED);
        assertCode(() -> today.check(bucket, "user:1"), ErrorCode.RATE_LIMITED);

        // 막힌 두 번은 세지 않았으므로 다른 사람이 아직 1번 쓸 수 있다
        today.check(bucket, "user:2");
        assertCode(() -> today.check(bucket, "user:3"), ErrorCode.AI_QUOTA_EXCEEDED);
    }
}
