package kr.ansimzip.auth.google;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class GoogleClientTest {
    final GoogleSettings settings =
            new GoogleSettings(
                    "our-client",
                    "test-secret",
                    "http://localhost/api/v1/auth/google/callback",
                    true);
    final Clock clock = Clock.fixed(Instant.parse("2026-11-07T00:00:00Z"), ZoneOffset.UTC);
    final JsonMapper json = JsonMapper.builder().build();

    Map<String, Object> claims() {
        return new HashMap<>(
                Map.of(
                        "iss",
                        "https://accounts.google.com",
                        "aud",
                        "our-client",
                        "exp",
                        clock.instant().getEpochSecond() + 300,
                        "nonce",
                        "expected-nonce",
                        "sub",
                        "google-sub"));
    }

    String jwt(Map<String, Object> claims) {
        return jwt("RS256", claims);
    }

    String jwt(String alg, Map<String, Object> claims) {
        var b64 = Base64.getUrlEncoder().withoutPadding();
        return b64.encodeToString(json.writeValueAsBytes(Map.of("alg", alg)))
                + "."
                + b64.encodeToString(json.writeValueAsBytes(claims))
                + ".signature";
    }

    @Test
    void 올바른_클레임에서_sub만_반환하고_허용된_발급자와_복수_대상을_검사한다() {
        var client = new GoogleClient(settings, clock);
        var c = claims();
        c.put("email", "not-requested@example.test");
        c.put("name", "not-requested");
        assertEquals("google-sub", client.validate(jwt(c), "expected-nonce"));
        c.put("iss", "accounts.google.com");
        assertEquals("google-sub", client.validate(jwt(c), "expected-nonce"));
        c.put("aud", List.of("our-client", "other"));
        assertThrows(IllegalStateException.class, () -> client.validate(jwt(c), "expected-nonce"));
        c.put("azp", "our-client");
        assertEquals("google-sub", client.validate(jwt(c), "expected-nonce"));
    }

    @Test
    void 발급자_대상_만료_nonce_sub의_잘못된_값과_누락을_거절한다() {
        var client = new GoogleClient(settings, clock);
        for (var bad :
                List.of(
                        Map.entry("iss", (Object) "evil"),
                        Map.entry("aud", (Object) "other"),
                        Map.entry("aud", (Object) List.of("other")),
                        Map.entry("exp", (Object) clock.instant().getEpochSecond()),
                        Map.entry("exp", (Object) "9999999999"),
                        Map.entry("nonce", (Object) "wrong"),
                        Map.entry("sub", (Object) ""),
                        Map.entry("sub", (Object) "x".repeat(256)),
                        Map.entry("sub", (Object) 12),
                        Map.entry("azp", (Object) "other"))) {
            var c = claims();
            c.put(bad.getKey(), bad.getValue());
            assertThrows(
                    IllegalStateException.class,
                    () -> client.validate(jwt(c), "expected-nonce"),
                    bad.getKey());
        }
        for (String field : List.of("iss", "aud", "exp", "nonce", "sub")) {
            var c = claims();
            c.remove(field);
            assertThrows(
                    IllegalStateException.class,
                    () -> client.validate(jwt(c), "expected-nonce"),
                    field);
        }
        assertThrows(
                IllegalStateException.class,
                () -> client.validate(jwt("none", claims()), "expected-nonce"));
        for (String token : List.of("bad", "a.b.", "a.b.c", "x".repeat(32769)))
            assertThrows(
                    IllegalStateException.class, () -> client.validate(token, "expected-nonce"));
    }

    @Test
    void 토큰_교환은_서버_form으로만_보내고_구글_오류_본문을_전파하지_않는다() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var body = new AtomicReference<String>();
        var response =
                new AtomicReference<>(
                        json.writeValueAsString(
                                Map.of("id_token", jwt(claims()), "access_token", "discard-this")));
        server.createContext(
                "/token",
                x -> {
                    body.set(new String(x.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                    byte[] bytes = response.get().getBytes(StandardCharsets.UTF_8);
                    x.getResponseHeaders().add("Content-Type", "application/json");
                    x.sendResponseHeaders(200, bytes.length);
                    x.getResponseBody().write(bytes);
                    x.close();
                });
        server.start();
        try {
            var client =
                    new GoogleClient(
                            settings,
                            clock,
                            "http://127.0.0.1:" + server.getAddress().getPort() + "/token");
            assertEquals("google-sub", client.identify("private-code", "expected-nonce"));
            assertTrue(body.get().contains("grant_type=authorization_code"));
            assertTrue(body.get().contains("client_secret=test-secret"));
            assertTrue(body.get().contains("code=private-code"));
            response.set("{\"error\":\"provider-private-body\"}");
            var failure =
                    assertThrows(
                            IllegalStateException.class,
                            () -> client.identify("private-code", "expected-nonce"));
            assertEquals("Google login failed", failure.getMessage());
            assertNull(failure.getCause());
        } finally {
            server.stop(0);
        }
    }

    @Test
    void 키가_없거나_운영_http_콜백이면_준비되지_않는다() {
        assertFalse(
                new GoogleSettings(
                                "",
                                "secret",
                                "https://ansimzip.kr/api/v1/auth/google/callback",
                                false)
                        .ready());
        assertFalse(
                new GoogleSettings(
                                "id",
                                "secret",
                                "http://localhost/api/v1/auth/google/callback",
                                false)
                        .ready());
        assertFalse(
                new GoogleSettings(
                                "id",
                                "secret",
                                "http://172.30.1.52/api/v1/auth/google/callback",
                                true)
                        .ready());
        assertFalse(
                new GoogleSettings(
                                "id",
                                "secret",
                                "https://ansimzip.kr/api/v1/auth/google/callback?extra=1",
                                false)
                        .ready());
        assertTrue(settings.ready());
        assertTrue(
                new GoogleSettings(
                                "id",
                                "secret",
                                "https://ansimzip.kr/api/v1/auth/google/callback",
                                false)
                        .ready());
    }
}
