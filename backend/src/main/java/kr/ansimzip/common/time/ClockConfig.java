package kr.ansimzip.common.time;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/**
 * "오늘"은 반드시 이 {@link Clock} 빈으로 구한다. {@code LocalDate.now()} 를 직접 부르면 시연 때 날짜를 옮길 수 없고 D-Day 테스트도
 * 날짜에 따라 깨진다. 프론트도 D-Day 를 계산하지 않고 서버 값을 쓴다 (API.md 2-1).
 */
@Configuration
public class ClockConfig {

    public static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

    @Bean
    @Profile("!demo")
    public Clock clock() {
        return Clock.system(SEOUL);
    }
}
