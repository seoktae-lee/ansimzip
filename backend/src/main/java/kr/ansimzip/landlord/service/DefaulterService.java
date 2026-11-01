package kr.ansimzip.landlord.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;
import kr.ansimzip.landlord.client.DefaulterListClient;
import kr.ansimzip.landlord.client.DefaulterListUnavailableException;
import kr.ansimzip.landlord.domain.DefaulterMatch;
import kr.ansimzip.landlord.dto.DefaulterResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 요청마다 HUG 명단을 받아 메모리에서 비교하고 버린다 (API.md 8-8). 키가 일반 유형이라 명단을 캐시하지 않는다.
 *
 * <p>입력 이름과 명단 내용은 로그에 남기지 않는다.
 */
@Service
public class DefaulterService {

    private static final Logger log = LoggerFactory.getLogger(DefaulterService.class);
    private static final DateTimeFormatter STANDARD_DATE =
            DateTimeFormatter.ofPattern("uuuuMMdd").withResolverStyle(ResolverStyle.STRICT);

    private final DefaulterListClient client;
    private final Clock clock;

    public DefaulterService(DefaulterListClient client, Clock clock) {
        this.client = client;
        this.clock = clock;
    }

    public DefaulterResponse check(String name) {
        List<DefaulterListClient.Row> rows;
        try {
            rows = client.fetchAll();
        } catch (DefaulterListUnavailableException e) {
            log.warn("상습 채무불이행자 명단 조회 불가: {}", e.getMessage());
            return unavailable();
        }

        // 기준일을 표기할 수 없는 명단은 "언제 기준으로 없다는 것인지" 말할 수 없다
        LocalDate baseDate =
                rows.stream()
                        .map(row -> parseDate(row.standardDate()))
                        .filter(Objects::nonNull)
                        .max(LocalDate::compareTo)
                        .orElse(null);
        if (baseDate == null) {
            log.warn("상습 채무불이행자 명단 조회 불가: 기준일을 읽지 못함");
            return unavailable();
        }

        List<DefaulterResponse.Item> items =
                rows.stream()
                        .filter(row -> DefaulterNameMatcher.matches(name, row.name()))
                        .map(DefaulterService::toItem)
                        .toList();
        return new DefaulterResponse(
                items.isEmpty() ? DefaulterMatch.NOT_MATCHED : DefaulterMatch.MATCHED,
                baseDate,
                now(),
                items);
    }

    private DefaulterResponse unavailable() {
        return new DefaulterResponse(DefaulterMatch.UNAVAILABLE, null, now(), List.of());
    }

    private OffsetDateTime now() {
        return OffsetDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }

    private static DefaulterResponse.Item toItem(DefaulterListClient.Row row) {
        boolean isCorporation = row.age() != null && "0".equals(row.age().strip());
        return new DefaulterResponse.Item(
                row.name(),
                isCorporation,
                isCorporation ? null : parseAge(row.age()),
                DefaulterRegion.of(row.address()));
    }

    private static Integer parseAge(String age) {
        try {
            return age == null ? null : Integer.valueOf(age.strip());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static LocalDate parseDate(String value) {
        try {
            return value == null ? null : LocalDate.parse(value.strip(), STANDARD_DATE);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
