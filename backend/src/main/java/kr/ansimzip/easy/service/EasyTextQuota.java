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
 * <p>AI 호출이 실패하면 {@link #refund} 로 돌려준다(실패한 시도로 하루 횟수를 잃지 않게). 돌려줄 때는 {@link #take} 가 센 날짜 키를 그대로
 * 쓴다. 23:59 에 세고 AI 답을 기다리다 자정을 넘겨 실패해도 다음 날 횟수가 늘지 않게.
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

    /** {@link #take} 가 센 한 번. 돌려줄 때 같은 날짜 키를 쓰려고 날짜를 들고 다닌다 */
    public record Use(long userId, String day, int remaining) {}

    public int dailyPerUser() {
        return dailyPerUser;
    }

    /** 한 번 쓴 것으로 센다. 남은 횟수는 {@link Use#remaining()} */
    public Use take(long userId) {
        String day = today();
        String user = userKey(userId, day);
        long used = increment(user);
        if (used > dailyPerUser) {
            throw new ApiException(ErrorCode.RATE_LIMITED, "오늘 쉬운 말 횟수를 다 썼어요");
        }
        long total = increment(totalKey(day));
        if (total > dailyTotal) {
            redis.opsForValue().decrement(user);
            throw new ApiException(ErrorCode.AI_QUOTA_EXCEEDED);
        }
        return new Use(userId, day, (int) (dailyPerUser - used));
    }

    /** AI 호출이 실패했으니 이번 한 번은 세지 않는다 */
    public void refund(Use use) {
        redis.opsForValue().decrement(userKey(use.userId(), use.day()));
        redis.opsForValue().decrement(totalKey(use.day()));
    }

    /**
     * Gemini 가 하루 한도 초과(429)를 돌려줬다 → 서비스 전체를 멈춘다. 이 사람 횟수는 센 날짜 키에서 돌려준다. 멈추는 건 지금 날짜(자정을 넘겼으면 새
     * 날)다. 공급자 한도가 찬 건 "지금"이기 때문
     */
    public void exhaustToday(Use use) {
        redis.opsForValue().decrement(userKey(use.userId(), use.day()));
        redis.opsForValue().set(totalKey(today()), Integer.toString(dailyTotal), KEEP);
    }

    public int remaining(long userId) {
        String value = redis.opsForValue().get(userKey(userId, today()));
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

    private static String userKey(long userId, String day) {
        return "easy:user:" + userId + ":" + day;
    }

    private static String totalKey(String day) {
        return "easy:total:" + day;
    }
}
