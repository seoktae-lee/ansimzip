package kr.ansimzip.auth.kakao;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;

@SpringBootTest
class KakaoLoginStateTest {
    @Autowired KakaoLoginState states;
    @Autowired StringRedisTemplate redis;

    @Test
    void 같은세션에서_한번만_소비하고_5분이내_만료() {
        var request = new MockHttpServletRequest();
        String token = states.begin(request, "/schedule");
        assertTrue(token.matches("[A-Za-z0-9_-]{43}"));
        long ttl = redis.getExpire(KakaoLoginState.PREFIX + token);
        assertTrue(ttl > 0 && ttl <= 300);
        assertEquals("/schedule", states.consume(request, token));
        assertNull(states.consume(request, token));
    }

    @Test
    void 다른브라우저_위조_누락토큰은_인증하지않음() {
        var request = new MockHttpServletRequest();
        String token = states.begin(request, "/schedule");
        assertNull(states.consume(new MockHttpServletRequest(), token));
        assertNull(states.consume(request, "bad"));
        assertNull(states.consume(request, null));
        assertEquals("/schedule", states.consume(request, token));
    }

    @Test
    void 세션이복제돼도_세션ID바인딩은_검사() {
        var request = new MockHttpServletRequest();
        String token = states.begin(request, "/schedule");
        var other = new MockHttpServletRequest();
        other.getSession().setAttribute(KakaoLoginState.ATTRIBUTE, token);
        assertNull(states.consume(other, token));
    }

    @Test
    void 만료되거나_새로그인요청으로대체된_요청은_거절() {
        var request = new MockHttpServletRequest();
        String old = states.begin(request, "/old");
        String token = states.begin(request, "//evil");
        assertNull(states.consume(request, old));
        redis.expire(KakaoLoginState.PREFIX + token, Duration.ZERO);
        assertNull(states.consume(request, token));
        String next = states.begin(request, "//evil");
        assertEquals("/timeline", states.consume(request, next));
    }
}
