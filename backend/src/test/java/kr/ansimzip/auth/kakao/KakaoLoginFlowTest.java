package kr.ansimzip.auth.kakao;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

import java.net.*;
import java.net.http.*;
import java.util.*;
import kr.ansimzip.auth.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.session.data.redis.RedisIndexedSessionRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 실제 HTTP·Redis 세션·PostgreSQL은 유지하고 카카오 외부 통신만 대체한다. */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "ansimzip.kakao.client-id=flow-test-client",
                    "ansimzip.kakao.client-secret=flow-test-secret",
            "ansimzip.kakao.redirect-uri=http://localhost/api/v1/auth/kakao/callback",
                    "ansimzip.kakao.allow-http=true"
        })
class KakaoLoginFlowTest {
    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired RedisIndexedSessionRepository sessions;
    @MockitoBean KakaoClient kakao;
    final List<Long> created = new ArrayList<>();
    CookieManager cookies;
    HttpClient client;

    @BeforeEach
    void setup() {
        cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        client =
                HttpClient.newBuilder()
                        .cookieHandler(cookies)
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
    }

    @AfterEach
    void cleanup() {
        created.forEach(users::deleteById);
    }

    HttpResponse<String> get(String path) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    String state(String path) throws Exception {
        var r =
                get(
                        "/api/v1/auth/kakao/login?redirect="
                                + URLEncoder.encode(path, java.nio.charset.StandardCharsets.UTF_8));
        assertEquals(302, r.statusCode());
        URI uri = URI.create(r.headers().firstValue("Location").orElseThrow());
        assertEquals("kauth.kakao.com", uri.getHost());
        for (String param : uri.getRawQuery().split("&")) {
            if (param.startsWith("state="))
                return URLDecoder.decode(
                        param.substring(6), java.nio.charset.StandardCharsets.UTF_8);
        }
        throw new AssertionError();
    }

    String session() {
        return cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals("SESSION"))
                .findFirst()
                .orElseThrow()
                .getValue();
    }

    @Test
    void 실제세션쿠키를회전하고_회원재사용_내정보조회_로그아웃까지() throws Exception {
        long id = 3000000000L + Math.abs(UUID.randomUUID().getLeastSignificantBits() % 1000000000);
        when(kakao.identify(anyString())).thenReturn(id);
        assertEquals(401, get("/api/v1/me").statusCode());
        String token = state("/schedule");
        String before = session();
        var result = get("/api/v1/auth/kakao/callback?state=" + token + "&code=fake");
        assertEquals(302, result.statusCode());
        assertEquals("/schedule", result.headers().firstValue("Location").orElseThrow());
        assertNotEquals(before, session());
        long uid = users.findByKakaoId(id).orElseThrow().getId();
        created.add(uid);
        assertEquals(1, sessions.findByPrincipalName(Long.toString(uid)).size());
        var me = get("/api/v1/me");
        assertEquals(200, me.statusCode());
        assertTrue(me.body().contains("\"id\":" + uid));
        assertFalse(me.body().contains("kakaoId"));
        // 한 번 쓴 콜백은 다시 외부 코드를 교환하지 않는다.
        assertEquals(
                KakaoLoginControllerFailure(),
                get("/api/v1/auth/kakao/callback?state=" + token + "&code=fake")
                        .headers()
                        .firstValue("Location")
                        .orElseThrow());
        verify(kakao, times(1)).identify(anyString());
        String next = state("/timeline?phase=DURING");
        get("/api/v1/auth/kakao/callback?state=" + next + "&code=again");
        assertEquals(uid, users.findByKakaoId(id).orElseThrow().getId());
        assertEquals(1, sessions.findByPrincipalName(Long.toString(uid)).size());
        assertEquals(200, get("/api/v1/schedule/manual").statusCode());
        var logout =
                client.send(
                        HttpRequest.newBuilder(
                                        URI.create(
                                                "http://localhost:" + port + "/api/v1/auth/logout"))
                                .POST(HttpRequest.BodyPublishers.noBody())
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(204, logout.statusCode());
        assertTrue(sessions.findByPrincipalName(Long.toString(uid)).isEmpty());
        assertEquals(401, get("/api/v1/me").statusCode());
    }

    @Test
    void 다른브라우저_콜백은실패하고_본래브라우저의취소도가입하지않음() throws Exception {
        String token = state("//evil.example");
        HttpClient other = HttpClient.newHttpClient();
        var fail =
                other.send(
                        HttpRequest.newBuilder(
                                        URI.create(
                                                "http://localhost:"
                                                        + port
                                                        + "/api/v1/auth/kakao/callback?state="
                                                        + token
                                                        + "&code=fake"))
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(302, fail.statusCode());
        assertEquals(
                KakaoLoginControllerFailure(), fail.headers().firstValue("Location").orElseThrow());
        var cancel = get("/api/v1/auth/kakao/callback?state=" + token + "&error=access_denied");
        assertEquals(
                KakaoLoginControllerFailure(),
                cancel.headers().firstValue("Location").orElseThrow());
        assertEquals(401, get("/api/v1/me").statusCode());
        verifyNoInteractions(kakao);
    }

    private String KakaoLoginControllerFailure() {
        return "/timeline?loginError=KAKAO_FAILED";
    }
}
