package kr.ansimzip.common.ratelimit;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.time.ClockConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * GPT 를 쓰는 API(카톡 추출 · 특약 대조)의 호출 제한. 사용자(비로그인은 IP)당 시간당 30회 (API.md 2-6). LLM 비용이 사용자 수가 아니라 호출 수에
 * 비례하기 때문.
 *
 * <pre>{@code
 * rateLimiter.check(RateLimiter.LLM, RateLimiter.subject(userId, request));
 * }</pre>
 *
 * <p>정각 기준 1시간 창(고정 창)이다. 창 경계에서 최대 2배까지 몰릴 수 있지만 비용 상한 용도로는 충분하다.
 *
 * <p>사람당 한도만으로는 계정을 여러 개 만들면 비용이 계정 수만큼 늘어난다. 그래서 바구니마다 서비스 전체 하루 상한(한국 날짜)을 따로 센다. 넘으면 {@code 429
 * AI_QUOTA_EXCEEDED}. 사람당 한도에 걸린 요청은 전체 횟수에 넣지 않는다(한 사람이 전체를 다 쓰지 못하게).
 */
@Component
public class RateLimiter {

    /** GPT 를 쓰는 두 기능(카톡 추출 · 특약 대조)이 한 바구니를 같이 쓴다. 쉬운 말(Gemini)은 easy 의 하루 한도를 따로 쓴다 */
    public static final String LLM = "llm";

    private static final Duration KEEP_DAY = Duration.ofDays(2);

    private final StringRedisTemplate redis;
    private final Clock clock;
    private final int limitPerHour;
    private final int dailyTotal;

    public RateLimiter(
            StringRedisTemplate redis,
            Clock clock,
            @Value("${ansimzip.rate-limit.llm-per-hour:30}") int limitPerHour,
            @Value("${ansimzip.rate-limit.llm-daily-total:300}") int dailyTotal) {
        this.redis = redis;
        this.clock = clock;
        this.limitPerHour = limitPerHour;
        this.dailyTotal = dailyTotal;
    }

    /**
     * 한 번 쓴 것으로 세고, 사람당 시간 한도를 넘었으면 {@code 429 RATE_LIMITED}, 서비스 전체 하루 상한을 넘었으면 {@code 429
     * AI_QUOTA_EXCEEDED}
     */
    public void check(String bucket, String subject) {
        long hour = clock.instant().getEpochSecond() / 3600;
        String key = "ratelimit:" + bucket + ":" + subject + ":" + hour;
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1) {
            redis.expire(key, Duration.ofHours(1));
        }
        if (count != null && count > limitPerHour) {
            throw new ApiException(ErrorCode.RATE_LIMITED);
        }
        String totalKey = totalKey(bucket, LocalDate.now(clock.withZone(ClockConfig.SEOUL)));
        Long total = redis.opsForValue().increment(totalKey);
        if (total != null && total == 1) {
            redis.expire(totalKey, KEEP_DAY);
        }
        if (total != null && total > dailyTotal) {
            throw new ApiException(ErrorCode.AI_QUOTA_EXCEEDED);
        }
    }

    static String totalKey(String bucket, LocalDate day) {
        return "ratelimit:" + bucket + ":total:" + day;
    }

    /**
     * 로그인 사용자는 id, 비로그인은 IP. 배포 시 nginx 가 {@code X-Forwarded-For} 를 붙이므로 그 첫 값을 쓴다(nginx 를 거치지 않는
     * 요청은 서버에 닿지 않는 구성이 전제).
     */
    public static String subject(Long userId, HttpServletRequest request) {
        if (userId != null) {
            return "user:" + userId;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        String ip =
                forwarded != null && !forwarded.isBlank()
                        ? forwarded.split(",")[0].trim()
                        : request.getRemoteAddr();
        return "ip:" + ip;
    }
}
