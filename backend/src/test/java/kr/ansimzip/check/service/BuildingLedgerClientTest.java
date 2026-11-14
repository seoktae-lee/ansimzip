package kr.ansimzip.check.service;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import kr.ansimzip.check.dto.BuildingLedgerResponse.Match;
import kr.ansimzip.common.error.*;
import org.junit.jupiter.api.*;

class BuildingLedgerClientTest {
    static final String PNU = "1168010600103160000";
    HttpServer server;
    ExecutorService executor;
    final List<String> requests = new CopyOnWriteArrayList<>();
    Function<String, String> response =
            op ->
                    page(
                            1,
                            1,
                            op.contains("Title")
                                    ? title("101")
                                    : area("101", "1204호", "1", "49.93"));
    int status = 200;
    long delay = 0;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        executor = Executors.newCachedThreadPool();
        server.setExecutor(executor);
        server.createContext(
                "/",
                e -> {
                    try {
                        requests.add(e.getRequestURI().toString());
                        if (delay > 0) Thread.sleep(delay);
                        byte[] bytes =
                                response.apply(e.getRequestURI().toString())
                                        .getBytes(StandardCharsets.UTF_8);
                        e.getResponseHeaders().set("Content-Type", "application/xml");
                        e.sendResponseHeaders(status, bytes.length);
                        e.getResponseBody().write(bytes);
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    } finally {
                        e.close();
                    }
                });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
        executor.shutdownNow();
    }

    BuildingLedgerClient client() {
        return client(Duration.ofSeconds(5));
    }

    BuildingLedgerClient client(Duration timeout) {
        return new BuildingLedgerClient(
                "fake+/key",
                Clock.fixed(Instant.parse("2026-11-01T00:00:00Z"), ZoneOffset.UTC),
                "http://127.0.0.1:" + server.getAddress().getPort() + "/",
                timeout);
    }

    static String lot() {
        return "<sigunguCd>11680</sigunguCd><bjdongCd>10600</bjdongCd><platGbCd>0</platGbCd><bun>0316</bun><ji>0000</ji>";
    }

    static String title(String dong) {
        return "<item>"
                + lot()
                + "<mainAtchGbCd>0</mainAtchGbCd><dongNm>"
                + dong
                + "</dongNm><bldNm>test</bldNm><mainPurpsCdNm>공동주택</mainPurpsCdNm><etcPurps>아파트</etcPurps><useAprDay>20030512</useAprDay></item>";
    }

    static String area(String dong, String ho, String kind, String area) {
        return "<item>"
                + lot()
                + "<mainAtchGbCd>0</mainAtchGbCd><dongNm>"
                + dong
                + "</dongNm><hoNm>"
                + ho
                + "</hoNm><exposPubuseGbCd>"
                + kind
                + "</exposPubuseGbCd><area>"
                + area
                + "</area><etcPurps>아파트</etcPurps></item>";
    }

    static String page(int page, int total, String rows) {
        return "<response><header><resultCode>00</resultCode></header><body><items>"
                + rows
                + "</items><numOfRows>1000</numOfRows><pageNo>"
                + page
                + "</pageNo><totalCount>"
                + total
                + "</totalCount></body></response>";
    }

    @Test
    void matchesOnlyExactParcelUnitAndExclusiveArea() {
        response =
                op ->
                        op.contains("Title")
                                ? page(1, 1, title("101"))
                                : page(
                                        1,
                                        3,
                                        area("102", "1204호", "1", "100")
                                                + area("101", "1204호", "2", "30")
                                                + area("101", "1204호", "1", "49.9300"));
        var value = client().lookup(PNU, "101동", "1204");
        assertTrue(value.isUnitFound());
        assertEquals(Match.MATCHED, value.unitMatchStatus());
        assertEquals("49.9300", value.unit().exclusiveArea().toPlainString());
        assertEquals("2003-05-12", value.approvalDate().toString());
        assertEquals("2026-11-01T09:00+09:00", value.checkedAt().toString());
        assertTrue(requests.getFirst().contains("bun=0316"));
        assertTrue(requests.getFirst().contains("platGbCd=0"));
        assertTrue(requests.getFirst().contains("serviceKey=fake%2B%2Fkey"));
    }

    @Test
    void emptyAndMissingUnitAreExplicitAndNotErrors() {
        response = op -> page(1, 0, "");
        assertEquals(Match.NOT_FOUND, client().lookup(PNU, "101", "1204").unitMatchStatus());
        response = op -> page(1, 1, title("101"));
        assertEquals(Match.NOT_REQUESTED, client().lookup(PNU, "101", "").unitMatchStatus());
    }

    @Test
    void neverPicksDifferentDongOrStripsLeadingZero() {
        assertEquals(Match.NOT_FOUND, client().lookup(PNU, "0101", "1204").unitMatchStatus());
        assertEquals(Match.NOT_FOUND, client().lookup(PNU, "", "1204").unitMatchStatus());
        response =
                op ->
                        op.contains("Title")
                                ? page(1, 1, title("101"))
                                : page(1, 1, area("102", "1204", "1", "49.93"));
        assertEquals(Match.NOT_FOUND, client().lookup(PNU, "101", "1204").unitMatchStatus());
    }

    @Test
    void duplicateExclusiveRowsAndDuplicateTitlesAreAmbiguous() {
        response =
                op ->
                        op.contains("Title")
                                ? page(1, 1, title("101"))
                                : page(
                                        1,
                                        2,
                                        area("101", "1204", "1", "30")
                                                + area("101", "1204", "1", "20"));
        var value = client().lookup(PNU, "101", "1204");
        assertEquals(Match.AMBIGUOUS, value.unitMatchStatus());
        assertNull(value.unit());
        response = op -> page(1, 2, title("101") + title("101"));
        assertEquals(Match.AMBIGUOUS, client().lookup(PNU, "101", "1204").unitMatchStatus());
    }

    @Test
    void missingOrInvalidAreaNeverBecomesZeroOrMatched() {
        for (String area : List.of("", "0", "-1", "NaN", "49,93")) {
            response =
                    op ->
                            op.contains("Title")
                                    ? page(1, 1, title("101"))
                                    : page(1, 1, area("101", "1204", "1", area));
            assertEquals(Match.INCOMPLETE, client().lookup(PNU, "101", "1204").unitMatchStatus());
        }
    }

    @Test
    void allPagesAreReadBeforeChoosingOneTitle() {
        response =
                op ->
                        !op.contains("Title")
                                ? page(1, 1, area("101", "1204", "1", "49.93"))
                                : op.contains("pageNo=2")
                                        ? page(2, 1001, title("101"))
                                        : page(1, 1001, title("102").repeat(1000));
        assertEquals(Match.MATCHED, client().lookup(PNU, "101", "1204").unitMatchStatus());
        assertEquals(3, requests.size());
    }

    @Test
    void mismatchedParcelAndOversizedOrPartialPagesFailClosed() {
        for (String xml :
                List.of(
                        page(1, 1, title("101")).replace("<bun>0316</bun>", "<bun>0317</bun>"),
                        page(1, 10001, title("101")),
                        page(2, 1, title("101")),
                        page(1, 2, title("101")),
                        page(1, 1, ""),
                        page(1, 1, title("101")).replace("<totalCount>1</totalCount>", ""))) {
            response = op -> xml;
            assertEquals(
                    ErrorCode.EXTERNAL_API_FAILED,
                    assertThrows(ApiException.class, () -> client().lookup(PNU, "101", "1204"))
                            .getCode());
        }
    }

    @Test
    void agencyErrorsAndDoctypeNeverLeakKeysOrCreateEmptySuccess() {
        for (String xml :
                List.of(
                        "<OpenAPI_ServiceResponse><returnAuthMsg>fake+/key</returnAuthMsg></OpenAPI_ServiceResponse>",
                        "<html>fake+/key</html>",
                        page(1, 0, "").replace("00", "30"),
                        "<!DOCTYPE response [<!ENTITY x SYSTEM 'file:///etc/passwd'>]><response>&x;</response>")) {
            response = op -> xml;
            var e = assertThrows(ApiException.class, () -> client().lookup(PNU, "101", "1204"));
            assertEquals(ErrorCode.EXTERNAL_API_FAILED, e.getCode());
            assertFalse(e.getMessage().contains("fake"));
            assertNull(e.getCause());
        }
        status = 403;
        assertEquals(
                ErrorCode.EXTERNAL_API_FAILED,
                assertThrows(ApiException.class, () -> client().lookup(PNU, "101", "1204"))
                        .getCode());
    }

    @Test
    void invalidInputsAndMissingKeyDoNotCallAgency() {
        for (String pnu : List.of("", "1168010600303160000", "116801060010316000x"))
            assertEquals(
                    ErrorCode.VALIDATION_FAILED,
                    assertThrows(ApiException.class, () -> client().lookup(pnu, "101", "1204"))
                            .getCode());
        assertThrows(ApiException.class, () -> client().lookup(PNU, "a".repeat(51), "1204"));
        assertThrows(ApiException.class, () -> client().lookup(PNU, "101", "12\n04"));
        assertEquals(
                ErrorCode.EXTERNAL_API_FAILED,
                assertThrows(
                                ApiException.class,
                                () ->
                                        new BuildingLedgerClient(
                                                        "",
                                                        Clock.systemUTC(),
                                                        "unused",
                                                        Duration.ofSeconds(5))
                                                .lookup(PNU, "101", "1204"))
                        .getCode());
        assertTrue(requests.isEmpty());
    }

    @Test
    void timeoutIsMappedWithoutRawUri() {
        delay = 500;
        var e =
                assertThrows(
                        ApiException.class,
                        () -> client(Duration.ofMillis(100)).lookup(PNU, "101", "1204"));
        assertEquals(ErrorCode.EXTERNAL_API_TIMEOUT, e.getCode());
        assertNull(e.getCause());
    }

    @Test
    void acceptsDocumentedSingleObjectAndArrayJsonAndExplicitZero() {
        String titleJson =
                "{\"mainAtchGbCd\":\"0\",\"sigunguCd\":\"11680\",\"bjdongCd\":\"10600\",\"platGbCd\":\"0\",\"bun\":316,\"ji\":0,\"dongNm\":\"101\",\"bldNm\":\"test\"}";
        String areaJson =
                titleJson.substring(0, titleJson.length() - 1)
                        + ",\"hoNm\":\"1204호\",\"exposPubuseGbCd\":\"1\",\"area\":49.93,\"etcPurps\":\"아파트\"}";
        for (boolean array : List.of(false, true)) {
            response = op -> jsonPage(op.contains("Title") ? titleJson : areaJson, array);
            assertEquals(Match.MATCHED, client().lookup(PNU, "101", "1204").unitMatchStatus());
        }
        response =
                op ->
                        "{\"response\":{\"header\":{\"resultCode\":\"00\"},\"body\":{\"numOfRows\":1000,\"pageNo\":1,\"totalCount\":0,\"items\":\"\"}}}";
        assertEquals(Match.NOT_FOUND, client().lookup(PNU, "101", "1204").unitMatchStatus());
    }

    static String jsonPage(String item, boolean array) {
        return "{\"response\":{\"header\":{\"resultCode\":\"00\"},\"body\":{\"numOfRows\":1000,\"pageNo\":1,\"totalCount\":1,\"items\":{\"item\":"
                + (array ? "[" + item + "]" : item)
                + "}}}}";
    }

    @Test
    void mountainParcelUsesOneInsteadOfPnuTwo() {
        response = op -> page(1, 0, "");
        client().lookup("1168010600203160000", "101", "1204");
        assertTrue(requests.getFirst().contains("platGbCd=1"));
    }

    @Test
    void agencyCanCapRequestedThousandRowsToHundredWithoutLosingLaterPages() {
        response =
                op -> {
                    if (!op.contains("Title"))
                        return page(1, 1, area("101", "1204", "1", "49.93"))
                                .replace(
                                        "<numOfRows>1000</numOfRows>",
                                        "<numOfRows>100</numOfRows>");
                    String rows = op.contains("pageNo=2") ? title("101") : title("102").repeat(100);
                    return page(op.contains("pageNo=2") ? 2 : 1, 101, rows)
                            .replace("<numOfRows>1000</numOfRows>", "<numOfRows>100</numOfRows>");
                };
        assertEquals(Match.MATCHED, client().lookup(PNU, "101", "1204").unitMatchStatus());
        assertEquals(3, requests.size());
    }

    @Test
    void largeComplexFiltersBothUnitSpellingsBeforeReadingEveryPage() {
        response =
                op -> {
                    if (op.contains("Title")) return page(1, 1, title("101"));
                    if (op.contains("hoNm=1204%ED%98%B8"))
                        return page(1, 1, area("101", "1204호", "1", "49.93"));
                    if (op.contains("hoNm=1204")) return page(1, 0, "");
                    return page(1, 17767, area("101", "1204호", "1", "49.93"));
                };

        assertEquals(Match.MATCHED, client().lookup(PNU, "101", "1204").unitMatchStatus());
        assertEquals(4, requests.size());
        assertTrue(requests.get(2).contains("hoNm=1204"));
        assertTrue(requests.get(3).contains("hoNm=1204%ED%98%B8"));
        assertFalse(requests.get(1).contains("hoNm="));
    }

    @Test
    void changingPageSizeOrInvalidCapNeverBecomesPartialSuccess() {
        for (String cap : List.of("0", "1001")) {
            response =
                    op ->
                            page(1, 1, title("101"))
                                    .replace(
                                            "<numOfRows>1000</numOfRows>",
                                            "<numOfRows>" + cap + "</numOfRows>");
            assertEquals(
                    ErrorCode.EXTERNAL_API_FAILED,
                    assertThrows(ApiException.class, () -> client().lookup(PNU, "101", "1204"))
                            .getCode());
        }
        response =
                op ->
                        op.contains("pageNo=2")
                                ? page(2, 101, title("101"))
                                : page(1, 101, title("102").repeat(100))
                                        .replace(
                                                "<numOfRows>1000</numOfRows>",
                                                "<numOfRows>100</numOfRows>");
        assertEquals(
                ErrorCode.EXTERNAL_API_FAILED,
                assertThrows(ApiException.class, () -> client().lookup(PNU, "101", "1204"))
                        .getCode());
    }
}
