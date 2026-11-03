package kr.ansimzip.landlord.client;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/** HUG 명단 실제 호출. 실측 3~6초라 다른 외부 API의 5초 대신 10초까지 기다린다 (API.md 8-8). */
public class HugDefaulterListClient implements DefaulterListClient {

    static final String BASE_URL = "https://www.khug.or.kr/defaultOnDebitList.do";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Map<String, String>>> ROWS = new TypeReference<>() {};

    private final RestClient restClient;
    private final String apiKey;

    public HugDefaulterListClient(String apiKey) {
        this(apiKey, BASE_URL, TIMEOUT);
    }

    HugDefaulterListClient(String apiKey, String baseUrl, Duration timeout) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(timeout).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(timeout);
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.apiKey = apiKey;
    }

    @Override
    public List<Row> fetchAll() {
        byte[] body;
        try {
            // 공식 안내의 "API KEY" 가 아니라 API_KEY 만 동작한다 (API.md 8-8)
            body =
                    restClient
                            .get()
                            .uri(uri -> uri.queryParam("API_KEY", "{key}").build(apiKey))
                            .retrieve()
                            .body(byte[].class);
        } catch (RuntimeException e) {
            // 어떤 실패든 "명단 조회 불가"로 끝나야 한다. 원인 메시지에 키가 든 주소가 섞일 수 있어 종류만 남긴다
            throw new DefaulterListUnavailableException("HUG 호출 실패: " + e.getClass().getName());
        }
        return parse(body);
    }

    static List<Row> parse(byte[] body) {
        if (body == null) {
            throw new DefaulterListUnavailableException("HUG 응답이 비었다");
        }
        List<Map<String, String>> rows;
        try {
            rows = JSON.readValue(body, ROWS);
        } catch (JacksonException e) {
            throw new DefaulterListUnavailableException("HUG 응답 형식이 다르다");
        }
        // 빈 명단은 "모두 명단에 없음"으로 보이므로 정상으로 치지 않는다
        if (rows == null || rows.isEmpty()) {
            throw new DefaulterListUnavailableException("HUG 명단이 비었다");
        }
        // 오류도 HTTP 200 + [{"ERROR_CODE":"31","ERROR_MSG":"..."}] 로 온다
        return rows.stream().map(HugDefaulterListClient::toRow).toList();
    }

    private static Row toRow(Map<String, String> row) {
        if (row == null) {
            throw new DefaulterListUnavailableException("HUG 응답에 빈 항목이 있다");
        }
        if (row.containsKey("ERROR_CODE")) {
            throw new DefaulterListUnavailableException("HUG 오류 " + row.get("ERROR_CODE"));
        }
        if (row.get("CUST_NM") == null || row.get("CUST_NM").isBlank()) {
            throw new DefaulterListUnavailableException("HUG 응답에 이름 없는 항목이 있다");
        }
        return new Row(row.get("STDD_DT"), row.get("CUST_NM"), row.get("AGE"), row.get("ADDR"));
    }
}
