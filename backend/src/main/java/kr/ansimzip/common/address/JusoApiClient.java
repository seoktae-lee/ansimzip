package kr.ansimzip.common.address;

import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/** 도로명주소 검색 API 실제 호출. 외부 API 타임아웃은 5초 (API.md 2-1). */
public class JusoApiClient implements JusoClient {

    static final String BASE_URL = "https://business.juso.go.kr/addrlink/addrLinkApi.do";
    private static final Duration TIMEOUT = Duration.ofSeconds(5);

    /**
     * 검색어 문제로 나는 오류(검색어 없음·너무 짧음·특수문자 등). 사용자 입력 탓이므로 장애가 아니라 "결과 없음"으로 돌려준다. 키 오류(E0001)나 시스템
     * 오류(-999)는 장애로 본다.
     */
    private static final Set<String> KEYWORD_ERRORS =
            Set.of(
                    "E0005", "E0006", "E0008", "E0009", "E0010", "E0011", "E0012", "E0013", "E0014",
                    "E0015");

    private final RestClient restClient;
    private final String apiKey;

    public JusoApiClient(String apiKey) {
        this(apiKey, BASE_URL);
    }

    JusoApiClient(String apiKey, String baseUrl) {
        HttpClient http = HttpClient.newBuilder().connectTimeout(TIMEOUT).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(http);
        factory.setReadTimeout(TIMEOUT);
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.apiKey = apiKey;
    }

    @Override
    public Page search(String keyword, int page, int size) {
        JusoResponse response;
        try {
            response =
                    restClient
                            .get()
                            .uri(
                                    uri ->
                                            uri.queryParam("confmKey", apiKey)
                                                    .queryParam("currentPage", page)
                                                    .queryParam("countPerPage", size)
                                                    .queryParam("keyword", keyword)
                                                    .queryParam("resultType", "json")
                                                    .build())
                            .retrieve()
                            .body(JusoResponse.class);
        } catch (ResourceAccessException e) {
            boolean timeout = e.getCause() instanceof HttpTimeoutException;
            throw new ApiException(
                    timeout ? ErrorCode.EXTERNAL_API_TIMEOUT : ErrorCode.EXTERNAL_API_FAILED,
                    "도로명주소 API 연결 실패",
                    e);
        } catch (RestClientException e) {
            throw new ApiException(ErrorCode.EXTERNAL_API_FAILED, "도로명주소 API 오류", e);
        }
        return toPage(response);
    }

    static Page toPage(JusoResponse response) {
        if (response == null || response.results() == null || response.results().common() == null) {
            throw new ApiException(ErrorCode.EXTERNAL_API_FAILED, "도로명주소 API 응답이 비었다");
        }
        JusoResponse.Common common = response.results().common();
        if (KEYWORD_ERRORS.contains(common.errorCode())) {
            return new Page(0, List.of());
        }
        if (!"0".equals(common.errorCode())) {
            throw new ApiException(
                    ErrorCode.EXTERNAL_API_FAILED,
                    "도로명주소 API 오류 " + common.errorCode() + " " + common.errorMessage());
        }
        List<Row> rows = response.results().juso() == null ? List.of() : response.results().juso();
        return new Page(parseInt(common.totalCount()), rows);
    }

    private static int parseInt(String value) {
        try {
            return value == null ? 0 : Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /** 도로명주소 API 응답 껍데기. {@code totalCount} 는 문자열로 온다. */
    record JusoResponse(Results results) {
        record Results(Common common, List<Row> juso) {}

        record Common(String errorCode, String errorMessage, String totalCount) {}
    }
}
