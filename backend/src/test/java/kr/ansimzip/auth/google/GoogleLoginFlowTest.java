package kr.ansimzip.auth.google;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import kr.ansimzip.auth.controller.GoogleLoginController;
import kr.ansimzip.auth.repository.UserRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.session.data.redis.RedisIndexedSessionRepository;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "ansimzip.google.client-id=flow-client",
            "ansimzip.google.client-secret=flow-secret",
            "ansimzip.google.redirect-uri=http://localhost/api/v1/auth/google/callback",
            "ansimzip.google.allow-http=true"
        })
class GoogleLoginFlowTest {
    @LocalServerPort int port;
    @Autowired UserRepository users;
    @Autowired RedisIndexedSessionRepository sessions;
    @MockitoBean GoogleClient google;
    final Set<Long> created = new HashSet<>();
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
        for (Long id : created) {
            sessions.findByPrincipalName(id.toString()).keySet().forEach(sessions::deleteById);
            users.deleteById(id);
        }
    }

    HttpResponse<String> get(String path) throws Exception {
        return client.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }

    Map<String, String> start(String redirect) throws Exception {
        var response =
                get(
                        "/api/v1/auth/google/login?redirect="
                                + URLEncoder.encode(redirect, StandardCharsets.UTF_8));
        assertEquals(302, response.statusCode());
        assertEquals("no-store", response.headers().firstValue("Cache-Control").orElseThrow());
        assertEquals("no-referrer", response.headers().firstValue("Referrer-Policy").orElseThrow());
        URI uri = URI.create(response.headers().firstValue("Location").orElseThrow());
        assertEquals("accounts.google.com", uri.getHost());
        var params = new HashMap<String, String>();
        for (String part : uri.getRawQuery().split("&")) {
            String[] pair = part.split("=", 2);
            params.put(pair[0], URLDecoder.decode(pair[1], StandardCharsets.UTF_8));
        }
        assertEquals("openid", params.get("scope"));
        assertEquals("select_account", params.get("prompt"));
        assertEquals("code", params.get("response_type"));
        assertFalse(params.containsKey("client_secret"));
        return params;
    }

    String cookie() {
        return cookies.getCookieStore().getCookies().stream()
                .filter(c -> c.getName().equals("SESSION"))
                .findFirst()
                .orElseThrow()
                .getValue();
    }

    @Test
    void 회원을_만들고_세션을_회전해_원래_화면으로_복귀하고_재로그인과_로그아웃한다() throws Exception {
        String sub = UUID.randomUUID().toString();
        var auth = start("/schedule?mode=manual");
        String before = cookie();
        when(google.identify("test-code", auth.get("nonce"))).thenReturn(sub);
        var response =
                get("/api/v1/auth/google/callback?state=" + auth.get("state") + "&code=test-code");
        assertEquals(302, response.statusCode());
        assertEquals(
                "/schedule?mode=manual", response.headers().firstValue("Location").orElseThrow());
        assertNotEquals(before, cookie());
        long id = users.findByGoogleSub(sub).orElseThrow().getId();
        created.add(id);
        assertEquals(1, sessions.findByPrincipalName(Long.toString(id)).size());
        var me = get("/api/v1/me");
        assertEquals(200, me.statusCode());
        assertTrue(me.body().contains("\"id\":" + id));
        assertFalse(me.body().contains(sub));
        assertFalse(me.body().contains("googleSub"));
        assertEquals(
                GoogleLoginController.FAILED,
                get("/api/v1/auth/google/callback?state=" + auth.get("state") + "&code=test-code")
                        .headers()
                        .firstValue("Location")
                        .orElseThrow());
        verify(google, times(1)).identify(anyString(), anyString());
        var next = start("/timeline");
        when(google.identify("next-code", next.get("nonce"))).thenReturn(sub);
        get("/api/v1/auth/google/callback?state=" + next.get("state") + "&code=next-code");
        assertEquals(id, users.findByGoogleSub(sub).orElseThrow().getId());
        var logout =
                client.send(
                        HttpRequest.newBuilder(
                                        URI.create(
                                                "http://localhost:" + port + "/api/v1/auth/logout"))
                                .POST(HttpRequest.BodyPublishers.noBody())
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(204, logout.statusCode());
        assertEquals(401, get("/api/v1/me").statusCode());
        assertTrue(sessions.findByPrincipalName(Long.toString(id)).isEmpty());
    }

    @Test
    void 다른_브라우저_콜백과_취소는_토큰을_교환하지_않고_state를_재사용하지_않는다() throws Exception {
        var auth = start("//evil.example");
        var other = HttpClient.newHttpClient();
        var stolen =
                other.send(
                        HttpRequest.newBuilder(
                                        URI.create(
                                                "http://localhost:"
                                                        + port
                                                        + "/api/v1/auth/google/callback?state="
                                                        + auth.get("state")
                                                        + "&code=stolen"))
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
        assertEquals(
                GoogleLoginController.FAILED,
                stolen.headers().firstValue("Location").orElseThrow());
        var cancel =
                get(
                        "/api/v1/auth/google/callback?state="
                                + auth.get("state")
                                + "&error=access_denied");
        assertEquals(
                GoogleLoginController.FAILED,
                cancel.headers().firstValue("Location").orElseThrow());
        get("/api/v1/auth/google/callback?state=" + auth.get("state") + "&code=retry");
        verifyNoInteractions(google);
        assertEquals(401, get("/api/v1/me").statusCode());
    }

    @Test
    void 잘못된_코드나_기관_실패도_민감정보_없이_실패주소로_보낸다() throws Exception {
        for (String query : List.of("", "&code=", "&code=" + "x".repeat(2049))) {
            var auth = start("/timeline");
            assertEquals(
                    GoogleLoginController.FAILED,
                    get("/api/v1/auth/google/callback?state=" + auth.get("state") + query)
                            .headers()
                            .firstValue("Location")
                            .orElseThrow());
        }
        verifyNoInteractions(google);
        var auth = start("/timeline");
        when(google.identify(anyString(), anyString()))
                .thenThrow(new IllegalStateException("sensitive-provider-response"));
        var response =
                get("/api/v1/auth/google/callback?state=" + auth.get("state") + "&code=failed");
        assertEquals(
                GoogleLoginController.FAILED,
                response.headers().firstValue("Location").orElseThrow());
        assertFalse(response.body().contains("sensitive"));
        assertEquals(401, get("/api/v1/me").statusCode());
    }

    @Test
    void 외부_복귀_주소는_타임라인으로_바꾼다() throws Exception {
        String sub = UUID.randomUUID().toString();
        var auth = start("https://evil.example");
        when(google.identify(anyString(), eq(auth.get("nonce")))).thenReturn(sub);
        assertEquals(
                "/timeline",
                get("/api/v1/auth/google/callback?state=" + auth.get("state") + "&code=ok")
                        .headers()
                        .firstValue("Location")
                        .orElseThrow());
        created.add(users.findByGoogleSub(sub).orElseThrow().getId());
    }
}
