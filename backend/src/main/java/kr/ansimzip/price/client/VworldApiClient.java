package kr.ansimzip.price.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 브이월드 실제 호출. 결과는 HTTP 상태가 아니라 본문 모양으로 판정한다(모두 200, API.md 8-9). */
public class VworldApiClient implements VworldPriceClient {

    private static final org.slf4j.Logger log =
            org.slf4j.LoggerFactory.getLogger(VworldApiClient.class);

    static final String BASE_URL = "https://api.vworld.kr/ned/data/getApartHousingPriceAttr";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final RestClient restClient;
    private final String apiKey;
    private final String domain;

    public VworldApiClient(String apiKey, String domain) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(TIMEOUT);
        this.restClient = RestClient.builder().baseUrl(BASE_URL).requestFactory(factory).build();
        this.apiKey = apiKey;
        this.domain = domain;
    }

    @Override
    public Result fetch(String pnu, String dongNm, String hoNm) {
        byte[] body;
        try {
            body =
                    restClient
                            .get()
                            .uri(
                                    uri -> {
                                        uri.queryParam("key", "{key}")
                                                .queryParam("domain", "{domain}")
                                                .queryParam("pnu", "{pnu}")
                                                .queryParam("hoNm", "{ho}")
                                                .queryParam("format", "json")
                                                .queryParam("numOfRows", "1000")
                                                .queryParam("pageNo", "1");
                                        if (dongNm != null) {
                                            uri.queryParam("dongNm", "{dong}");
                                        }
                                        return dongNm == null
                                                ? uri.build(apiKey, domain, pnu, hoNm)
                                                : uri.build(apiKey, domain, pnu, hoNm, dongNm);
                                    })
                            .retrieve()
                            .body(byte[].class);
        } catch (RuntimeException e) {
            // 주소에 키가 들어 있어 메시지는 남기지 않고 종류만
            log.warn("브이월드 호출 실패: {}", e.getClass().getName());
            return Result.unavailable();
        }
        Result result = parse(body);
        if (result.status() == Status.UNAVAILABLE) {
            log.warn("브이월드 응답을 해석하지 못함 ({} bytes)", body == null ? 0 : body.length);
        }
        return result;
    }

    static Result parse(byte[] body) {
        if (body == null) {
            return Result.unavailable();
        }
        JsonNode root;
        try {
            root = JSON.readTree(body);
        } catch (RuntimeException e) {
            return Result.unavailable();
        }
        JsonNode prices = root.path("apartHousingPrices");
        // 정상 응답에도 "resultCode": "" 가 온다(2026-11-03 실호출). 값이 있을 때만 오류
        if (!text(prices, "resultCode").isEmpty()) {
            return Result.unavailable(); // INVALID_KEY · INCORRECT_KEY · INVALID_RANGE 등
        }
        JsonNode fields = prices.path("field");
        if (fields.isArray() && !fields.isEmpty()) {
            List<Row> rows = new ArrayList<>();
            for (JsonNode f : fields) {
                Row row = toRow(f);
                if (row != null) {
                    rows.add(row);
                }
            }
            // 줄은 왔는데 하나도 못 읽었으면 "공시가격 없음"이라 단정하지 않는다
            return rows.isEmpty()
                    ? Result.unavailable()
                    : new Result(Status.FOUND, List.copyOf(rows));
        }
        // 0건은 최상위가 response 이고 totalCount "0" (2026-11-03 실호출: {"response": {"totalCount": "0",
        // ...}})
        JsonNode response = root.path("response");
        if (!response.isMissingNode() && "0".equals(text(response, "totalCount"))) {
            return new Result(Status.NOT_FOUND, List.of());
        }
        return Result.unavailable();
    }

    /** 숫자 칸이 이상한 줄("-" 등)은 그 줄만 건너뛴다. 한 줄 때문에 전체가 500 이 되지 않게. */
    private static Row toRow(JsonNode f) {
        String price = text(f, "pblntfPc").replace(",", "");
        String year = text(f, "stdrYear");
        try {
            return new Row(
                    Long.parseLong(price),
                    Integer.parseInt(year),
                    text(f, "dongNm"),
                    text(f, "hoNm"),
                    text(f, "lastUpdtDt"));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isMissingNode() || v.isNull() ? "" : v.asString().trim();
    }
}
