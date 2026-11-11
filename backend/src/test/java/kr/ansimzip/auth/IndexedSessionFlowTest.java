package kr.ansimzip.auth;

import static org.junit.jupiter.api.Assertions.*;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.session.data.redis.RedisIndexedSessionRepository;
import org.springframework.session.data.redis.RedisSessionRepository;
import org.springframework.test.context.ActiveProfiles;

/** 실제 HTTP·Redis 저장소로 로그인별 색인과 회원별 일괄 세션 삭제를 검증한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
class IndexedSessionFlowTest {
    @LocalServerPort int port;
    @Autowired RedisIndexedSessionRepository sessions;
    @Autowired UserRepository users;
    private final List<User> created = new ArrayList<>();

    @AfterEach
    void cleanup() {
        for (User user : created) {
            sessions.findByPrincipalName(user.getId().toString())
                    .keySet()
                    .forEach(sessions::deleteById);
            users.deleteById(user.getId());
        }
    }

    @Test
    void 회원별_두_브라우저_세션을_찾고_지워도_다른_회원은_유지된다() throws Exception {
        User first = user();
        User other = user();
        Browser a = new Browser();
        Browser b = new Browser();
        Browser c = new Browser();
        a.login(first);
        b.login(first);
        c.login(other);

        var indexed = sessions.findByPrincipalName(first.getId().toString());
        assertEquals(2, indexed.size());
        indexed.values()
                .forEach(
                        session -> {
                            assertEquals(first.getId(), session.getAttribute(SessionUser.USER_ID));
                            assertEquals(
                                    first.getId().toString(),
                                    session.getAttribute(
                                            FindByIndexNameSessionRepository
                                                    .PRINCIPAL_NAME_INDEX_NAME));
                        });
        indexed.keySet().forEach(sessions::deleteById);

        assertTrue(sessions.findByPrincipalName(first.getId().toString()).isEmpty());
        assertEquals(401, a.getMe().statusCode());
        assertEquals(401, b.getMe().statusCode());
        assertEquals(200, c.getMe().statusCode());
        assertEquals(1, sessions.findByPrincipalName(other.getId().toString()).size());
    }

    @Test
    void 로그아웃은_현재_브라우저만_지운다() throws Exception {
        User user = user();
        Browser a = new Browser();
        Browser b = new Browser();
        a.login(user);
        b.login(user);

        assertEquals(204, a.post("/api/v1/auth/logout", "").statusCode());
        assertEquals(401, a.getMe().statusCode());
        assertEquals(200, b.getMe().statusCode());
        assertEquals(1, sessions.findByPrincipalName(user.getId().toString()).size());
    }

    @Test
    void 같은_브라우저에서_계정을_바꾸면_기존_회원_색인과_세션_id를_남기지_않는다() throws Exception {
        User first = user();
        User second = user();
        Browser browser = new Browser();
        browser.login(first);
        String oldId =
                sessions.findByPrincipalName(first.getId().toString()).keySet().iterator().next();
        browser.login(second);

        assertNull(sessions.findById(oldId));
        assertTrue(sessions.findByPrincipalName(first.getId().toString()).isEmpty());
        var next = sessions.findByPrincipalName(second.getId().toString());
        assertEquals(1, next.size());
        assertFalse(next.containsKey(oldId));
        assertEquals(200, browser.getMe().statusCode());
        assertTrue(browser.getMe().body().contains("\"id\":" + second.getId()));
    }

    @Test
    void 전환_전_세션은_색인_없이_로그인_유지되지_않는다() throws Exception {
        User user = user();
        // Boot 4에서 이전 spring.session.redis.namespace는 적용되지 않아 기본 공간도 함께 확인한다.
        for (String namespace : List.of("spring:session", "ansimzip:session")) {
            var legacy = new RedisSessionRepository(sessions.getSessionRedisOperations());
            legacy.setRedisKeyNamespace(namespace);
            var old = legacy.createSession();
            Session oldSession = old;
            oldSession.setAttribute(SessionUser.USER_ID, user.getId());
            legacy.save(old);
            try {
                Browser browser = new Browser();
                String encoded =
                        Base64.getEncoder()
                                .encodeToString(
                                        oldSession.getId().getBytes(StandardCharsets.UTF_8));
                HttpCookie cookie = new HttpCookie("SESSION", encoded);
                cookie.setPath("/");
                cookie.setVersion(0);
                browser.cookies
                        .getCookieStore()
                        .add(URI.create("http://localhost:" + port), cookie);

                assertEquals(401, browser.getMe().statusCode());
                assertTrue(sessions.findByPrincipalName(user.getId().toString()).isEmpty());
                assertNotNull(legacy.findById(oldSession.getId()));
            } finally {
                legacy.deleteById(oldSession.getId());
            }
        }
    }

    private User user() {
        User user =
                users.save(
                        User.dev(
                                "idx-" + UUID.randomUUID().toString().substring(0, 12),
                                OffsetDateTime.now()));
        created.add(user);
        return user;
    }

    private class Browser {
        final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
        final HttpClient client =
                HttpClient.newBuilder()
                        .cookieHandler(cookies)
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();

        void login(User user) throws Exception {
            assertEquals(
                    204,
                    post("/api/v1/auth/dev-login", "{\"nickname\":\"" + user.getNickname() + "\"}")
                            .statusCode());
            assertEquals(200, getMe().statusCode());
        }

        HttpResponse<String> getMe() throws Exception {
            return client.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/me"))
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> post(String path, String body) throws Exception {
            return client.send(
                    HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                            .header("Content-Type", "application/json")
                            .POST(HttpRequest.BodyPublishers.ofString(body))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }
}
