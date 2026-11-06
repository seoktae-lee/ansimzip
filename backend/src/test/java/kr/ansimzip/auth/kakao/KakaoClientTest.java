package kr.ansimzip.auth.kakao;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;

class KakaoClientTest {
    HttpServer server;
    String base;
    final AtomicReference<String> body = new AtomicReference<>();
    final AtomicReference<String> bearer = new AtomicReference<>();
    final AtomicInteger calls = new AtomicInteger();

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        server.createContext(
                "/user",
                e -> {
                    calls.incrementAndGet();
                    bearer.set(e.getRequestHeaders().getFirst("Authorization"));
                    byte[] data =
                            "{\"id\":12345,\"kakao_account\":{\"email\":\"ignored@example.test\"}}"
                                    .getBytes(StandardCharsets.UTF_8);
                    e.getResponseHeaders().add("Content-Type", "application/json");
                    e.sendResponseHeaders(200, data.length);
                    e.getResponseBody().write(data);
                    e.close();
                });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    KakaoClient client() {
        return new KakaoClient(
                new KakaoSettings(
                        "test-client",
                        "test-secret",
                        "http://localhost/api/v1/auth/kakao/callback",
                        true),
                base + "/token",
                base + "/user");
    }

    void token(int status, String json) {
        server.createContext(
                "/token",
                e -> {
                    body.set(new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                    byte[] data = json.getBytes(StandardCharsets.UTF_8);
                    e.getResponseHeaders().add("Content-Type", "application/json");
                    e.sendResponseHeaders(status, data.length);
                    e.getResponseBody().write(data);
                    e.close();
                });
    }

    @Test
    void 코드는_form으로교환하고_Bearer로회원번호만_읽음() {
        token(200, "{\"access_token\":\"fake-access\",\"refresh_token\":\"ignore\"}");
        assertEquals(12345, client().identify("code+a&b"));
        assertTrue(body.get().contains("code=code%2Ba%26b"));
        assertTrue(body.get().contains("client_secret=test-secret"));
        assertTrue(body.get().contains("grant_type=authorization_code"));
        assertEquals("Bearer fake-access", bearer.get());
    }

    @Test
    void 제공자실패는_가짜사용자없이_중단() {
        token(400, "{\"error\":\"invalid_grant\"}");
        assertThrows(RuntimeException.class, () -> client().identify("invalid"));
        assertEquals(0, calls.get());
    }

    @Test
    void 빈토큰응답은_회원조회하지않음() {
        token(200, "{}");
        assertThrows(RuntimeException.class, () -> client().identify("invalid"));
        assertEquals(0, calls.get());
    }

    @Test
    void 리다이렉트를따라_시크릿을다른곳에전달하지않음() {
        server.createContext(
                "/token",
                e -> {
                    e.getResponseHeaders().add("Location", base + "/user");
                    e.sendResponseHeaders(307, -1);
                    e.close();
                });
        assertThrows(RuntimeException.class, () -> client().identify("invalid"));
        assertEquals(0, calls.get());
    }
}
