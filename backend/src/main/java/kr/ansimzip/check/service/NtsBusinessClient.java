package kr.ansimzip.check.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpTimeoutException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import kr.ansimzip.check.dto.BusinessStatusResponse;
import kr.ansimzip.check.dto.BusinessStatusResponse.Status;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class NtsBusinessClient {
    static final String ENDPOINT = "https://api.odcloud.kr/api/nts-businessman/v1/status";
    private final String key;
    private final String endpoint;
    private final Clock clock;
    private final RestClient client;

    @Autowired
    public NtsBusinessClient(@Value("${ansimzip.business.api-key:}") String key, Clock clock) {
        this(key, clock, ENDPOINT, Duration.ofSeconds(5));
    }

    NtsBusinessClient(String key, Clock clock, String endpoint, Duration timeout) {
        this.key = key;
        this.clock = clock;
        this.endpoint = endpoint;
        var factory =
                new JdkClientHttpRequestFactory(
                        HttpClient.newBuilder()
                                .connectTimeout(timeout)
                                .followRedirects(HttpClient.Redirect.NEVER)
                                .build());
        factory.setReadTimeout(timeout);
        client = RestClient.builder().requestFactory(factory).build();
    }

    public BusinessStatusResponse lookup(String number) {
        if (key.isBlank()) throw failed();
        URI uri =
                UriComponentsBuilder.fromUriString(endpoint)
                        .queryParam("serviceKey", "{key}")
                        .queryParam("returnType", "JSON")
                        .encode()
                        .buildAndExpand(key)
                        .toUri();
        Response body;
        try {
            body =
                    client.post()
                            .uri(uri)
                            .contentType(MediaType.APPLICATION_JSON)
                            .accept(MediaType.APPLICATION_JSON)
                            .body(Map.of("b_no", List.of(number)))
                            .retrieve()
                            .body(Response.class);
        } catch (ResourceAccessException e) {
            // 예외 원문에는 인증키가 든 URI가 포함될 수 있어 응답/로그에 전파하지 않는다.
            Throwable cause = e;
            while (cause != null) {
                if (cause instanceof HttpTimeoutException
                        || cause instanceof java.net.SocketTimeoutException)
                    throw new ApiException(ErrorCode.EXTERNAL_API_TIMEOUT, "국세청 조회 시간이 초과됐어요");
                cause = cause.getCause();
            }
            throw failed();
        } catch (RestClientException e) {
            throw failed();
        }
        return map(number, body);
    }

    BusinessStatusResponse map(String number, Response body) {
        if (body == null
                || !"OK".equals(body.statusCode())
                || !Integer.valueOf(1).equals(body.requestCount())
                || body.data() == null
                || body.data().size() != 1
                || body.data().getFirst() == null) throw failed();
        Row row = body.data().getFirst();
        if (!number.equals(row.number())) throw failed();
        Status status =
                switch (row.code() == null ? "" : row.code()) {
                    case "01" -> Status.ACTIVE;
                    case "02" -> Status.SUSPENDED;
                    case "03" -> Status.CLOSED;
                    case "" -> {
                        String message = row.taxType() == null ? "" : row.taxType().strip();
                        if (message.endsWith("."))
                            message = message.substring(0, message.length() - 1);
                        // 실제 미등록 응답에는 match_cnt가 생략될 수 있다. 안내 문구는 반드시 검증한다.
                        if ((body.matchCount() != null && body.matchCount() != 0)
                                || !message.equals("국세청에 등록되지 않은 사업자등록번호입니다")) throw failed();
                        yield Status.NOT_REGISTERED;
                    }
                    default -> throw failed();
                };
        if (status != Status.NOT_REGISTERED && !Integer.valueOf(1).equals(body.matchCount()))
            throw failed();
        LocalDate closed = null;
        if (status == Status.CLOSED && row.endDate() != null && !row.endDate().isBlank()) {
            try {
                closed = LocalDate.parse(row.endDate(), DateTimeFormatter.BASIC_ISO_DATE);
            } catch (DateTimeParseException e) {
                throw failed();
            }
        }
        return new BusinessStatusResponse(
                number,
                status,
                closed,
                OffsetDateTime.now(clock)
                        .atZoneSameInstant(ZoneId.of("Asia/Seoul"))
                        .toOffsetDateTime());
    }

    private static ApiException failed() {
        return new ApiException(
                ErrorCode.EXTERNAL_API_FAILED, "국세청 조회에 연결하지 못했어요. 잠시 후 다시 확인해 주세요");
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(
            @JsonProperty("status_code") String statusCode,
            @JsonProperty("request_cnt") Integer requestCount,
            @JsonProperty("match_cnt") Integer matchCount,
            List<Row> data) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Row(
            @JsonProperty("b_no") String number,
            @JsonProperty("b_stt_cd") String code,
            @JsonProperty("tax_type") String taxType,
            @JsonProperty("end_dt") String endDate) {}
}
