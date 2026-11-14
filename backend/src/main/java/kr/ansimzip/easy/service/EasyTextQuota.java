package kr.ansimzip.easy.service;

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
 * 쉬운 말 하루 한도. 한국 시간 날짜가 바뀌면(자정) 새로 센다.
 *
 * <ul>
 *   <li>한 사람 하루 {@code dailyPerUser}회 (기본 10). 넘으면 {@code 429 RATE_LIMITED}
 *   <li>서비스 전체 하루 {@code dailyTotal}회. 넘으면 {@code 429 AI_QUOTA_EXCEEDED}. Gemini 무료 등급 한도 안에서만 쓰려는
 *       것이라 무료 등급 하루 요청 수(RPD)보다 낮게 둔다. 요금이 사람 수가 아니라 호출 수에 비례하므로 이게 요금 폭탄을 막는 핵심 장치다
 * </ul>
 *
 * <p>AI 호출이 실패하면 {@link #refund} 로 돌려준다(실패한 시도로 하루 횟수를 잃지 않게).
 */
@Component
public class EasyTextQuota {

    private static final Duration KEEP = Duration.ofDays(2);

    private final StringRedisTemplate redis;
    private final Clock clock;
    private final int dailyPerUser;
    private final int dailyTotal;

    public EasyTextQuota(
            StringRedisTemplate redis,
            Clock clock,
            @Value("${ansimzip.easy.daily-per-user:10}") int dailyPerUser,
            @Value("${ansimzip.easy.daily-total:200}") int dailyTotal) {
        this.redis = redis;
        this.clock = clock;
        this.dailyPerUser = dailyPerUser;
        this.dailyTotal = dailyTotal;
    }

    public int dailyPerUser() {
        return dailyPerUser;
    }

    /** 한 번 쓴 것으로 센다. 남은 횟수를 돌려준다 */
    public int take(long userId) {
        String user = userKey(userId);
        long used = increment(user);
        if (used > dailyPerUser) {
            throw new ApiException(ErrorCode.RATE_LIMITED, "오늘 쉬운 말 횟수를 다 썼어요");
        }
        long total = increment(totalKey());
        if (total > dailyTotal) {
            redis.opsForValue().decrement(user);
            throw new ApiException(ErrorCode.AI_QUOTA_EXCEEDED);
        }
        return (int) (dailyPerUser - used);
    }

    /** AI 호출이 실패했으니 이번 한 번은 세지 않는다 */
    public void refund(long userId) {
        redis.opsForValue().decrement(userKey(userId));
        redis.opsForValue().decrement(totalKey());
    }

    /** Gemini 가 한도 초과(429)를 돌려줬다 → 오늘은 서비스 전체를 멈춘다. 이 사람 횟수는 돌려준다 */
    public void exhaustToday(long userId) {
        redis.opsForValue().decrement(userKey(userId));
        redis.opsForValue().set(totalKey(), Integer.toString(dailyTotal), KEEP);
    }

    public int remaining(long userId) {
        String value = redis.opsForValue().get(userKey(userId));
        long used = value == null ? 0 : Long.parseLong(value);
        return (int) Math.max(0, Math.min(dailyPerUser, dailyPerUser - used));
    }

    private long increment(String key) {
        Long count = redis.opsForValue().increment(key);
        if (count != null && count == 1) {
            redis.expire(key, KEEP);
        }
        return count == null ? 0 : count;
    }

    private String today() {
        return LocalDate.now(clock.withZone(ClockConfig.SEOUL)).toString();
    }

    private String userKey(long userId) {
        return "easy:user:" + userId + ":" + today();
    }

    private String totalKey() {
        return "easy:total:" + today();
    }
}
