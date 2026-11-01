package kr.ansimzip.check.service;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.List;
import java.util.concurrent.atomic.*;
import kr.ansimzip.check.dto.BusinessStatusResponse.Status;
import kr.ansimzip.common.error.*;
import org.junit.jupiter.api.*;

class NtsBusinessClientTest {
    HttpServer server;
    String endpoint;
    AtomicInteger calls = new AtomicInteger();
    AtomicReference<String> rawQuery = new AtomicReference<>(),
            requestBody = new AtomicReference<>();
    String json;
    int status = 200;
    long delay = 0;
    final Clock clock = Clock.fixed(Instant.parse("2026-11-01T15:01:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(java.util.concurrent.Executors.newVirtualThreadPerTaskExecutor());
        server.createContext(
                "/status",
                e -> {
                    calls.incrementAndGet();
                    rawQuery.set(e.getRequestURI().getRawQuery());
                    requestBody.set(
                            new String(e.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                    try {
                        Thread.sleep(delay);
                    } catch (InterruptedException ignored) {
                    }
                    byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
                    e.getResponseHeaders().add("Content-Type", "application/json");
                    e.sendResponseHeaders(status, bytes.length);
                    e.getResponseBody().write(bytes);
                    e.close();
                });
        server.start();
        endpoint = "http://127.0.0.1:" + server.getAddress().getPort() + "/status";
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    NtsBusinessClient client(String key) {
        return new NtsBusinessClient(key, clock, endpoint, Duration.ofSeconds(1));
    }

    NtsBusinessClient.Row row(String code, String tax, String end) {
        return new NtsBusinessClient.Row("0000000000", code, tax, end);
    }

    NtsBusinessClient.Response response(int matches, NtsBusinessClient.Row row) {
        return new NtsBusinessClient.Response("OK", 1, matches, List.of(row));
    }

    @Test
    void 상태세가지와_폐업일_한국조회시각_매핑() {
        var c = client("test");
        assertEquals(
                Status.ACTIVE, c.map("0000000000", response(1, row("01", "type", ""))).status());
        assertEquals(
                Status.SUSPENDED, c.map("0000000000", response(1, row("02", "type", ""))).status());
        var closed = c.map("0000000000", response(1, row("03", "type", "20240229")));
        assertEquals(Status.CLOSED, closed.status());
        assertEquals(LocalDate.of(2024, 2, 29), closed.closedDate());
        assertEquals("2026-11-02T00:01+09:00", closed.checkedAt().toString());
        assertNull(c.map("0000000000", response(1, row("01", "type", "20240230"))).closedDate());
        assertNull(c.map("0000000000", response(1, row("03", "type", ""))).closedDate());
    }

    @Test
    void 명시적미등록안내만_미등록으로() {
        var c = client("test");
        for (String msg : List.of("국세청에 등록되지 않은 사업자등록번호입니다", "국세청에 등록되지 않은 사업자등록번호입니다."))
            assertEquals(
                    Status.NOT_REGISTERED,
                    c.map("0000000000", response(0, row("", msg, ""))).status());
    }

    @Test
    void 빈값이나_다른번호_알수없는코드_실패본문을_영업중이나미등록으로_꾸미지않음() {
        var c = client("test");
        for (var body :
                List.of(
                        new NtsBusinessClient.Response("ERROR", 1, 0, List.of(row("", "", ""))),
                        new NtsBusinessClient.Response("OK", 1, 0, List.of()),
                        new NtsBusinessClient.Response(
                                "OK",
                                1,
                                1,
                                List.of(new NtsBusinessClient.Row("1111111111", "01", "", ""))),
                        response(1, row("99", "", "")),
                        response(0, row("", "", "")),
                        response(0, row("01", "", "")),
                        response(1, row("03", "type", "20230229"))))
            assertEquals(
                    ErrorCode.EXTERNAL_API_FAILED,
                    assertThrows(ApiException.class, () -> c.map("0000000000", body)).getCode());
        assertThrows(ApiException.class, () -> c.map("0000000000", null));
    }

    @Test
    void 실제미등록응답의_matchCount생략을_허용하되_명시적안내와_건수는검증() {
        json =
                """
                {"request_cnt":1,"status_code":"OK","data":[{"b_no":"0000000000","b_stt_cd":"","tax_type":"국세청에 등록되지 않은 사업자등록번호입니다.","end_dt":""}]}
                """;
        assertEquals(Status.NOT_REGISTERED, client("test").lookup("0000000000").status());
        var c = client("test");
        for (var body :
                List.of(
                        new NtsBusinessClient.Response("OK", 1, null, List.of(row("", "", ""))),
                        response(1, row("", "국세청에 등록되지 않은 사업자등록번호입니다.", "")),
                        new NtsBusinessClient.Response(
                                "OK", 1, null, List.of(row("01", "type", "")))))
            assertThrows(ApiException.class, () -> c.map("0000000000", body));
    }

    @Test
    void 키없음은_외부호출없이_조회실패() {
        assertEquals(
                ErrorCode.EXTERNAL_API_FAILED,
                assertThrows(ApiException.class, () -> client("").lookup("0000000000")).getCode());
        assertEquals(0, calls.get());
    }

    @Test
    void POST본문과_인증키는한번만인코딩하고_캐시하지않음() {
        json =
                "{\"status_code\":\"OK\",\"request_cnt\":1,\"match_cnt\":1,\"data\":[{\"b_no\":\"0000000000\",\"b_stt_cd\":\"01\",\"end_dt\":\"\",\"ignored\":true}]}";
        var c = client("test+key/=");
        assertEquals(Status.ACTIVE, c.lookup("0000000000").status());
        c.lookup("0000000000");
        assertEquals(2, calls.get());
        assertTrue(rawQuery.get().contains("serviceKey=test%2Bkey%2F%3D"));
        assertEquals("{\"b_no\":[\"0000000000\"]}", requestBody.get());
    }

    @Test
    void 기관인증오류와_깨진JSON은_민감원문을노출하지않음() {
        status = 403;
        json = "{\"secret\":\"do-not-expose\"}";
        var e = assertThrows(ApiException.class, () -> client("key").lookup("0000000000"));
        assertEquals(ErrorCode.EXTERNAL_API_FAILED, e.getCode());
        assertFalse(e.getMessage().contains("do-not-expose"));
        assertNull(e.getCause());
        status = 200;
        json = "not json";
        assertEquals(
                ErrorCode.EXTERNAL_API_FAILED,
                assertThrows(ApiException.class, () -> client("key").lookup("0000000000"))
                        .getCode());
    }

    @Test
    void 읽기시간초과는504() {
        delay = 400;
        json = "{}";
        var c = new NtsBusinessClient("key", clock, endpoint, Duration.ofMillis(50));
        assertEquals(
                ErrorCode.EXTERNAL_API_TIMEOUT,
                assertThrows(ApiException.class, () -> c.lookup("0000000000")).getCode());
    }

    @Test
    void 리다이렉트는추종하지않음() throws Exception {
        server.removeContext("/status");
        server.createContext(
                "/status",
                e -> {
                    calls.incrementAndGet();
                    e.getResponseHeaders().add("Location", endpoint + "?redirected=true");
                    e.sendResponseHeaders(307, -1);
                    e.close();
                });
        assertEquals(
                ErrorCode.EXTERNAL_API_FAILED,
                assertThrows(ApiException.class, () -> client("key").lookup("0000000000"))
                        .getCode());
        assertEquals(1, calls.get());
    }
}
