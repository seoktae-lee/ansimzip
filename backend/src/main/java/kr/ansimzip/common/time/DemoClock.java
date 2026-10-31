package kr.ansimzip.common.time;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * 시연용 시계. {@code PUT /demo/clock} 으로 정한 시각부터 실제 시간처럼 흘러간다(멈추지 않음). 시연에서 "잔금일 아침 7시 59분"으로 옮겨 두고 1분
 * 뒤 알림이 오는 장면을 보여주려면 시계가 흘러야 한다.
 */
@Component
@Profile("demo")
public class DemoClock extends Clock {

    private final Clock base;
    private volatile Duration offset = Duration.ZERO;

    public DemoClock() {
        this(Clock.system(ClockConfig.SEOUL));
    }

    DemoClock(Clock base) {
        this.base = base;
    }

    public void setNow(OffsetDateTime now) {
        offset = Duration.between(base.instant(), now.toInstant());
    }

    public void reset() {
        offset = Duration.ZERO;
    }

    @Override
    public ZoneId getZone() {
        return ClockConfig.SEOUL;
    }

    @Override
    public Clock withZone(ZoneId zone) {
        return Clock.offset(base.withZone(zone), offset);
    }

    @Override
    public Instant instant() {
        return base.instant().plus(offset);
    }
}
