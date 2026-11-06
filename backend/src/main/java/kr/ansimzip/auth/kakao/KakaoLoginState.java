package kr.ansimzip.auth.kakao;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** 인가 요청은 5분·브라우저 세션 하나에 묶고 Redis GETDEL로 한 번만 소비한다. */
@Component
public class KakaoLoginState {
    static final String ATTRIBUTE = "ansimzip.kakaoState";
    static final String PREFIX = "ansimzip:oauth:kakao:";
    private final StringRedisTemplate redis;
    private final SecureRandom random = new SecureRandom();

    public KakaoLoginState(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public String begin(HttpServletRequest request, String redirect) {
        HttpSession session = request.getSession(true);
        Object previous = session.getAttribute(ATTRIBUTE);
        if (previous instanceof String old) redis.delete(PREFIX + old);
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        redis.opsForValue()
                .set(
                        PREFIX + state,
                        session.getId() + "\n" + LoginRedirect.safe(redirect),
                        Duration.ofMinutes(5));
        session.setAttribute(ATTRIBUTE, state);
        return state;
    }

    public String consume(HttpServletRequest request, String state) {
        HttpSession session = request.getSession(false);
        if (session == null || state == null || !state.matches("[A-Za-z0-9_-]{43}")) return null;
        Object expected = session.getAttribute(ATTRIBUTE);
        if (!(expected instanceof String token) || !equal(token, state)) return null;
        String value = redis.opsForValue().getAndDelete(PREFIX + state);
        session.removeAttribute(ATTRIBUTE);
        if (value == null) return null;
        int split = value.indexOf('\n');
        if (split < 0 || !equal(value.substring(0, split), session.getId())) return null;
        return LoginRedirect.safe(value.substring(split + 1));
    }

    private static boolean equal(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }
}
