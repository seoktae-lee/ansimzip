package kr.ansimzip.auth.google;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.mock.web.MockHttpServletRequest;

@SpringBootTest
class GoogleLoginStateTest {
    @Autowired GoogleLoginState states;
    @Autowired StringRedisTemplate redis;

    @Test
    void 같은_세션의_state와_nonce는_한번만_소비하고_5분_만료한다() {
        var request = new MockHttpServletRequest();
        var token = states.begin(request, "/schedule?mode=manual");
        assertTrue(token.state().matches("[A-Za-z0-9_-]{43}"));
        assertTrue(token.nonce().matches("[A-Za-z0-9_-]{43}"));
        assertNotEquals(token.state(), token.nonce());
        long ttl = redis.getExpire(GoogleLoginState.PREFIX + token.state());
        assertTrue(ttl > 0 && ttl <= 300);
        var result = states.consume(request, token.state());
        assertEquals(token.nonce(), result.nonce());
        assertEquals("/schedule?mode=manual", result.redirect());
        assertNull(states.consume(request, token.state()));
    }

    @Test
    void 다른_브라우저와_위조_누락_토큰은_거절한다() {
        var request = new MockHttpServletRequest();
        var token = states.begin(request, "/timeline");
        assertNull(states.consume(new MockHttpServletRequest(), token.state()));
        assertNull(states.consume(request, "bad"));
        assertNull(states.consume(request, null));
        assertNotNull(states.consume(request, token.state()));
    }

    @Test
    void 세션_속성을_복제해도_세션_id가_다르면_거절한다() {
        var request = new MockHttpServletRequest();
        var token = states.begin(request, "/timeline");
        var other = new MockHttpServletRequest();
        other.getSession().setAttribute(GoogleLoginState.ATTRIBUTE, token.state());
        assertNull(states.consume(other, token.state()));
    }

    @Test
    void 만료와_이전_요청_대체를_검사하고_외부_복귀를_막는다() {
        var request = new MockHttpServletRequest();
        var old = states.begin(request, "/old");
        var next = states.begin(request, "https://evil.example");
        assertNull(states.consume(request, old.state()));
        redis.expire(GoogleLoginState.PREFIX + next.state(), Duration.ZERO);
        assertNull(states.consume(request, next.state()));
        next = states.begin(request, "//evil.example");
        assertEquals("/timeline", states.consume(request, next.state()).redirect());
    }
}
