package kr.ansimzip.check.service;

import java.io.StringReader;
import java.math.BigDecimal;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import kr.ansimzip.check.dto.BuildingLedgerResponse;
import kr.ansimzip.check.dto.BuildingLedgerResponse.*;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import kr.ansimzip.common.time.ClockConfig;
import org.springframework.beans.factory.annotation.*;
import org.springframework.stereotype.Component;
import org.w3c.dom.*;
import org.xml.sax.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
public class BuildingLedgerClient {
    static final String ENDPOINT = "https://apis.data.go.kr/1613000/BldRgstHubService/";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    static final int PAGE_SIZE = 1000, MAX_ROWS = 10000;
    private final String key, endpoint;
    private final Clock clock;
    private final Duration timeout;
    private final HttpClient http;

    @Autowired
    public BuildingLedgerClient(@Value("${ansimzip.building.api-key:}") String key, Clock clock) {
        this(key, clock, ENDPOINT, Duration.ofSeconds(5));
    }

    BuildingLedgerClient(String key, Clock clock, String endpoint, Duration timeout) {
        this.key = key;
        this.clock = clock;
        this.endpoint = endpoint;
        this.timeout = timeout;
        http =
                HttpClient.newBuilder()
                        .connectTimeout(timeout)
                        .followRedirects(HttpClient.Redirect.NEVER)
                        .build();
    }

    public BuildingLedgerResponse lookup(String pnu, String dong, String ho) {
        validate(pnu, dong, ho);
        if (key.isBlank()) throw failed();
        long deadline = System.nanoTime() + timeout.toNanos();
        List<Row> titles =
                fetch("getBrTitleInfo", pnu, deadline).stream()
                        .filter(
                                r ->
                                        "0".equals(r.text("mainAtchGbCd"))
                                                && part(r.text("dongNm"), "동")
                                                        .equals(part(dong, "동")))
                        .toList();
        Row title = titles.size() == 1 ? titles.getFirst() : null;
        Match status;
        Unit unit = null;
        if (part(ho, "호").isEmpty()) status = Match.NOT_REQUESTED;
        else if (titles.size() > 1) status = Match.AMBIGUOUS;
        else if (title == null) status = Match.NOT_FOUND;
        else {
            var rows =
                    fetch("getBrExposPubuseAreaInfo", pnu, deadline, ho, null).stream()
                            .filter(
                                    r ->
                                            "1".equals(r.text("exposPubuseGbCd"))
                                                    && "0".equals(r.text("mainAtchGbCd"))
                                                    && part(r.text("dongNm"), "동")
                                                            .equals(part(dong, "동"))
                                                    && part(r.text("hoNm"), "호")
                                                            .equals(part(ho, "호")))
                            .toList();
            if (rows.isEmpty()) status = Match.NOT_FOUND;
            else if (rows.size() > 1) status = Match.AMBIGUOUS;
            else {
                Row row = rows.getFirst();
                BigDecimal area = area(row.text("area"));
                String purpose = nullable(row.text("etcPurps"));
                if (purpose == null) purpose = nullable(row.text("mainPurpsCdNm"));
                if (area == null || purpose == null) status = Match.INCOMPLETE;
                else {
                    status = Match.MATCHED;
                    unit = new Unit(row.text("dongNm"), row.text("hoNm"), area, purpose);
                }
            }
        }
        if (System.nanoTime() > deadline) throw timedOut();
        return new BuildingLedgerResponse(
                title == null ? null : nullable(title.text("bldNm")),
                title == null ? null : nullable(title.text("mainPurpsCdNm")),
                title == null ? null : nullable(title.text("etcPurps")),
                title == null ? null : date(title.text("useAprDay")),
                unit,
                unit != null,
                status,
                OffsetDateTime.now(clock.withZone(ClockConfig.SEOUL)));
    }

    static void validate(String pnu, String dong, String ho) {
        if (pnu == null || !pnu.matches("[0-9]{10}[12][0-9]{8}"))
            throw ApiException.invalid(
                    "pnu", pnu == null || pnu.isBlank() ? Reason.REQUIRED : Reason.INVALID_FORMAT);
        for (var field :
                Map.of("dong", dong == null ? "" : dong, "ho", ho == null ? "" : ho).entrySet()) {
            if (field.getValue().length() > 50)
                throw ApiException.invalid(field.getKey(), Reason.TOO_LONG);
            if (field.getValue().codePoints().anyMatch(Character::isISOControl))
                throw ApiException.invalid(field.getKey(), Reason.INVALID_FORMAT);
        }
    }

    static String part(String value, String suffix) {
        String result =
                Normalizer.normalize(value == null ? "" : value.strip(), Normalizer.Form.NFC);
        return (result.endsWith(suffix)
                        ? result.substring(0, result.length() - suffix.length())
                        : result)
                .strip();
    }

    private List<Row> fetch(String operation, String pnu, long deadline) {
        return fetch(operation, pnu, deadline, null, null);
    }

    private List<Row> fetch(
            String operation, String pnu, long deadline, String requestedHo, String filterHo) {
        List<Row> all = new ArrayList<>();
        Integer total = null;
        Integer pageSize = null;
        for (int page = 1; ; page++) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) throw timedOut();
            String query =
                    "serviceKey="
                            + URLEncoder.encode(key, StandardCharsets.UTF_8)
                            + "&sigunguCd="
                            + pnu.substring(0, 5)
                            + "&bjdongCd="
                            + pnu.substring(5, 10)
                            + "&platGbCd="
                            + (pnu.charAt(10) == '1' ? "0" : "1")
                            + "&bun="
                            + pnu.substring(11, 15)
                            + "&ji="
                            + pnu.substring(15, 19)
                            + "&numOfRows="
                            + PAGE_SIZE
                            + "&pageNo="
                            + page
                            + "&_type=json"
                            + (filterHo == null
                                    ? ""
                                    : "&hoNm="
                                            + URLEncoder.encode(filterHo, StandardCharsets.UTF_8));
            String body;
            try {
                var response =
                        http.send(
                                HttpRequest.newBuilder(
                                                URI.create(endpoint + operation + "?" + query))
                                        .timeout(Duration.ofNanos(remaining))
                                        .header("Accept", "application/json, application/xml")
                                        .GET()
                                        .build(),
                                HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (response.statusCode() != 200) throw failed();
                body = response.body();
            } catch (HttpTimeoutException e) {
                throw timedOut();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw failed();
            } catch (java.io.IOException | IllegalArgumentException e) {
                throw failed();
            }
            if (System.nanoTime() > deadline) throw timedOut();
            Page result = parse(body, page);
            // 기관은 호수 문자열을 정확히 비교한다. 큰 필지에서 전 행을 읽기 전에 두 표기를
            // 각각 조회하고, 아래 기존 서버 검증으로 동·호와 전유행을 다시 확인한다.
            if (requestedHo != null && filterHo == null && result.total() > PAGE_SIZE) {
                String number = part(requestedHo, "호");
                List<Row> filtered = new ArrayList<>(fetch(operation, pnu, deadline, null, number));
                filtered.addAll(fetch(operation, pnu, deadline, null, number + "호"));
                if (filtered.size() > MAX_ROWS) throw failed();
                return filtered;
            }
            if (total == null) total = result.total();
            if (pageSize == null) pageSize = result.size();
            if (pageSize != result.size()) throw failed();
            if (total != result.total() || total > MAX_ROWS) throw failed();
            int expected = Math.min(pageSize, total - all.size());
            if (result.rows().size() != expected) throw failed();
            for (Row row : result.rows()) {
                if (!pnu.substring(0, 5).equals(row.text("sigunguCd"))
                        || !pnu.substring(5, 10).equals(row.text("bjdongCd"))
                        || !(pnu.charAt(10) == '1' ? "0" : "1").equals(row.text("platGbCd"))
                        || !pnu.substring(11, 15).equals(lot(row.text("bun")))
                        || !pnu.substring(15, 19).equals(lot(row.text("ji")))) throw failed();
                if (!Set.of("0", "1").contains(row.text("mainAtchGbCd"))) throw failed();
                if (operation.equals("getBrExposPubuseAreaInfo")
                        && !Set.of("1", "2").contains(row.text("exposPubuseGbCd"))) throw failed();
                if (filterHo != null && !filterHo.equals(row.text("hoNm"))) throw failed();
            }
            all.addAll(result.rows());
            if (all.size() == total) return all;
        }
    }

    static Page parse(String xml, int page) {
        if (xml == null || xml.length() > 4_000_000) throw failed();
        if (xml.stripLeading().startsWith("{")) return parseJson(xml, page);
        try {
            var factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setAttribute(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
            var builder = factory.newDocumentBuilder();
            builder.setErrorHandler(
                    new ErrorHandler() {
                        public void warning(SAXParseException e) throws SAXException {
                            throw e;
                        }

                        public void error(SAXParseException e) throws SAXException {
                            throw e;
                        }

                        public void fatalError(SAXParseException e) throws SAXException {
                            throw e;
                        }
                    });
            Element root =
                    builder.parse(new InputSource(new StringReader(xml))).getDocumentElement();
            if (!root.getTagName().equals("response")) throw failed();
            Element header = child(root, "header"), body = child(root, "body");
            if (!"00".equals(value(header, "resultCode"))) throw failed();
            int total = number(value(body, "totalCount"));
            int size = number(value(body, "numOfRows"));
            if (number(value(body, "pageNo")) != page || size < 1 || size > PAGE_SIZE)
                throw failed();
            List<Row> rows = new ArrayList<>();
            Element items = child(body, "items");
            if (items != null)
                for (Node node = items.getFirstChild(); node != null; node = node.getNextSibling())
                    if (node instanceof Element item && item.getTagName().equals("item")) {
                        Map<String, String> fields = new HashMap<>();
                        for (Node field = item.getFirstChild();
                                field != null;
                                field = field.getNextSibling())
                            if (field instanceof Element e)
                                fields.put(e.getTagName(), e.getTextContent().strip());
                        rows.add(new Row(fields));
                    }
            return new Page(total, size, rows);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw failed();
        }
    }

    static Page parseJson(String json, int page) {
        try {
            JsonNode root = JSON.readTree(json).path("response");
            if (!"00".equals(scalar(root.path("header").path("resultCode")))) throw failed();
            JsonNode body = root.path("body");
            int total = number(scalar(body.path("totalCount")));
            int size = number(scalar(body.path("numOfRows")));
            if (number(scalar(body.path("pageNo"))) != page || size < 1 || size > PAGE_SIZE)
                throw failed();
            JsonNode items = body.path("items");
            JsonNode item = items.path("item");
            List<Row> rows = new ArrayList<>();
            if (item.isObject()) rows.add(jsonRow(item));
            else if (item.isArray()) for (JsonNode row : item) rows.add(jsonRow(row));
            else if (total != 0) throw failed();
            return new Page(total, size, rows);
        } catch (ApiException e) {
            throw e;
        } catch (Exception e) {
            throw failed();
        }
    }

    private static Row jsonRow(JsonNode node) {
        if (!node.isObject()) throw failed();
        Map<String, String> fields = new HashMap<>();
        for (var field : node.properties()) {
            if (field.getValue().isNull()) fields.put(field.getKey(), "");
            else fields.put(field.getKey(), scalar(field.getValue()));
        }
        return new Row(fields);
    }

    private static String scalar(JsonNode node) {
        if (!node.isString() && !node.isNumber()) throw failed();
        return node.asString().strip();
    }

    private static Element child(Element element, String name) {
        if (element == null) return null;
        for (Node n = element.getFirstChild(); n != null; n = n.getNextSibling())
            if (n instanceof Element e && e.getTagName().equals(name)) return e;
        return null;
    }

    private static String value(Element element, String name) {
        Element c = child(element, name);
        return c == null ? "" : c.getTextContent().strip();
    }

    private static int number(String s) {
        if (!s.matches("[0-9]{1,8}")) throw failed();
        return Integer.parseInt(s);
    }

    private static String nullable(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static String lot(String s) {
        return s.matches("[0-9]{1,4}")
                ? String.format(Locale.ROOT, "%04d", Integer.parseInt(s))
                : "";
    }

    private static BigDecimal area(String s) {
        try {
            if (!s.matches("[0-9]{1,10}(\\.[0-9]{1,8})?")) return null;
            BigDecimal n = new BigDecimal(s);
            return n.signum() > 0 ? n : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDate date(String s) {
        try {
            return s.matches("[0-9]{8}")
                    ? LocalDate.parse(s, DateTimeFormatter.BASIC_ISO_DATE)
                    : null;
        } catch (java.time.format.DateTimeParseException e) {
            return null;
        }
    }

    private static ApiException failed() {
        return new ApiException(
                ErrorCode.EXTERNAL_API_FAILED, "건축물대장을 확인하지 못했어요. 원본 확인 또는 잠시 후 재조회를 해 주세요");
    }

    private static ApiException timedOut() {
        return new ApiException(ErrorCode.EXTERNAL_API_TIMEOUT, "건축물대장 조회 시간이 초과됐어요");
    }

    record Row(Map<String, String> fields) {
        String text(String name) {
            return fields.getOrDefault(name, "");
        }
    }

    record Page(int total, int size, List<Row> rows) {}
}
