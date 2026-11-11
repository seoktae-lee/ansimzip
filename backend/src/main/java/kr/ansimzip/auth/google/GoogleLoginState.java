package kr.ansimzip.auth.google;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import kr.ansimzip.auth.kakao.LoginRedirect;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/** 구글 요청은 카카오와 별도 키로 5분 동안 보관하고 한 번만 소비한다. */
@Component
public class GoogleLoginState {
    static final String ATTRIBUTE = "ansimzip.googleState";
    static final String PREFIX = "ansimzip:oauth:google:";
    private final StringRedisTemplate redis;
    private final SecureRandom random = new SecureRandom();

    public GoogleLoginState(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public Request begin(HttpServletRequest request, String redirect) {
        HttpSession session = request.getSession(true);
        Object previous = session.getAttribute(ATTRIBUTE);
        if (previous instanceof String old) redis.delete(PREFIX + old);
        String state = token();
        String nonce = token();
        redis.opsForValue()
                .set(
                        PREFIX + state,
                        session.getId() + "\n" + nonce + "\n" + LoginRedirect.safe(redirect),
                        Duration.ofMinutes(5));
        session.setAttribute(ATTRIBUTE, state);
        return new Request(state, nonce);
    }

    public Authorization consume(HttpServletRequest request, String state) {
        HttpSession session = request.getSession(false);
        if (session == null || state == null || !state.matches("[A-Za-z0-9_-]{43}")) return null;
        Object expected = session.getAttribute(ATTRIBUTE);
        if (!(expected instanceof String token) || !equal(token, state)) return null;
        String value = redis.opsForValue().getAndDelete(PREFIX + state);
        session.removeAttribute(ATTRIBUTE);
        if (value == null) return null;
        String[] fields = value.split("\n", 3);
        if (fields.length != 3
                || !equal(fields[0], session.getId())
                || !fields[1].matches("[A-Za-z0-9_-]{43}")) return null;
        return new Authorization(LoginRedirect.safe(fields[2]), fields[1]);
    }

    private String token() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static boolean equal(String a, String b) {
        return MessageDigest.isEqual(
                a.getBytes(StandardCharsets.UTF_8), b.getBytes(StandardCharsets.UTF_8));
    }

    public record Request(String state, String nonce) {}

    public record Authorization(String redirect, String nonce) {}
}
