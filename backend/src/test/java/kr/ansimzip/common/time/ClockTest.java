package kr.ansimzip.common.time;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class ClockTest {

    @Test
    void 기본_시계는_서울_시간대() {
        assertThat(new ClockConfig().clock().getZone()).isEqualTo(ZoneId.of("Asia/Seoul"));
    }

    @Test
    void 서울_자정_직후는_UTC로는_전날이어도_서울_날짜를_쓴다() {
        // 2026-11-06 00:30 KST = 2026-11-05 15:30 UTC. 서버가 UTC 로 돌면 D-Day 가 하루 밀리는 함정
        Clock fixed = Clock.fixed(Instant.parse("2026-11-05T15:30:00Z"), ClockConfig.SEOUL);
        assertThat(LocalDate.now(fixed)).isEqualTo(LocalDate.of(2026, 11, 6));
        assertThat(OffsetDateTime.now(fixed).getOffset()).isEqualTo(ZoneOffset.ofHours(9));
    }

    @Test
    void 시연_시계는_정한_시각부터_흘러간다() {
        MutableClock base = new MutableClock(Instant.parse("2026-10-30T01:00:00Z"));
        DemoClock demo = new DemoClock(base);

        demo.setNow(OffsetDateTime.parse("2026-11-28T07:59:00+09:00"));
        assertThat(OffsetDateTime.now(demo)).isEqualTo("2026-11-28T07:59:00+09:00");

        base.advance(Duration.ofMinutes(1));
        assertThat(OffsetDateTime.now(demo)).isEqualTo("2026-11-28T08:00:00+09:00");

        demo.reset();
        assertThat(demo.instant()).isEqualTo(base.instant());
    }

    /** 테스트에서 실제 시간이 흐르는 것을 흉내 낸다 */
    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration d) {
            now = now.plus(d);
        }

        @Override
        public ZoneId getZone() {
            return ClockConfig.SEOUL;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
