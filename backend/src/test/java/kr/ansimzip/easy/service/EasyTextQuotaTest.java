package kr.ansimzip.easy.service;

import static org.assertj.core.api.Assertions.*;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.ThreadLocalRandom;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.time.ClockConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;

/** 실제 Redis 에서 하루 한도를 센다. 로컬 Docker / CI Redis 필요. 날짜가 2026-11-14 · 15 로 고정이라 실제 오늘 키와 겹치지 않는다. */
@SpringBootTest
class EasyTextQuotaTest {

    @Autowired StringRedisTemplate redis;

    /** 한국 시간 2026-11-14 23:59. 1분 뒤면 다음 날 */
    final Instant beforeMidnight = Instant.parse("2026-11-14T14:59:00Z");

    final long userId = -ThreadLocalRandom.current().nextLong(2, Long.MAX_VALUE / 2);
    final long otherUser = userId - 1;

    @BeforeEach
    @AfterEach
    void clean() {
        for (String day : new String[] {"2026-11-14", "2026-11-15"}) {
            redis.delete("easy:total:" + day);
            redis.delete("easy:user:" + userId + ":" + day);
            redis.delete("easy:user:" + otherUser + ":" + day);
        }
    }

    EasyTextQuota quota(Instant now, int perUser, int total) {
        return new EasyTextQuota(redis, Clock.fixed(now, ClockConfig.SEOUL), perUser, total);
    }

    static void assertCode(Runnable call, ErrorCode code) {
        assertThatThrownBy(call::run)
                .isInstanceOfSatisfying(
                        ApiException.class, e -> assertThat(e.getCode()).isEqualTo(code));
    }

    @Test
    void 한_사람_하루_한도를_넘으면_RATE_LIMITED_한국_자정에_다시_채워진다() {
        EasyTextQuota today = quota(beforeMidnight, 2, 100);

        assertThat(today.take(userId).remaining()).isEqualTo(1);
        assertThat(today.take(userId).remaining()).isZero();
        assertCode(() -> today.take(userId), ErrorCode.RATE_LIMITED);
        assertThat(today.remaining(userId)).isZero();

        EasyTextQuota tomorrow = quota(beforeMidnight.plusSeconds(60), 2, 100);
        assertThat(tomorrow.remaining(userId)).isEqualTo(2);
        assertThat(tomorrow.take(userId).remaining()).isEqualTo(1);
    }

    @Test
    void 서비스_전체_한도를_넘으면_AI_QUOTA_EXCEEDED_이고_그_사람_횟수는_돌려준다() {
        EasyTextQuota today = quota(beforeMidnight, 10, 1);

        today.take(userId);
        assertCode(() -> today.take(otherUser), ErrorCode.AI_QUOTA_EXCEEDED);
        assertThat(today.remaining(otherUser)).isEqualTo(10);
    }

    @Test
    void 실패는_돌려주고_공급자_한도_초과면_오늘은_멈춘다() {
        EasyTextQuota today = quota(beforeMidnight, 10, 100);

        today.refund(today.take(userId));
        assertThat(today.remaining(userId)).isEqualTo(10);

        today.exhaustToday(today.take(userId));
        assertThat(today.remaining(userId)).isEqualTo(10);
        assertCode(() -> today.take(otherUser), ErrorCode.AI_QUOTA_EXCEEDED);
    }

    @Test
    void 자정_전에_세고_자정_뒤에_실패해도_센_날짜에서_돌려준다() {
        EasyTextQuota today = quota(beforeMidnight, 10, 100);
        EasyTextQuota tomorrow = quota(beforeMidnight.plusSeconds(60), 10, 100);

        EasyTextQuota.Use use = today.take(userId);
        tomorrow.refund(use);

        assertThat(today.remaining(userId)).isEqualTo(10);
        assertThat(tomorrow.remaining(userId)).isEqualTo(10);
        assertThat(redis.opsForValue().get("easy:user:" + userId + ":2026-11-15")).isNull();
        assertThat(redis.opsForValue().get("easy:total:2026-11-15")).isNull();

        tomorrow.exhaustToday(today.take(userId));
        assertThat(today.remaining(userId)).isEqualTo(10);
        assertThat(tomorrow.remaining(userId)).isEqualTo(10);
        assertCode(() -> tomorrow.take(otherUser), ErrorCode.AI_QUOTA_EXCEEDED);
    }
}
