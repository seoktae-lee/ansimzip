package kr.ansimzip.landlord.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import kr.ansimzip.common.time.ClockConfig;
import kr.ansimzip.landlord.client.DefaulterListClient;
import kr.ansimzip.landlord.client.DefaulterListClient.Row;
import kr.ansimzip.landlord.client.DefaulterListUnavailableException;
import kr.ansimzip.landlord.domain.DefaulterMatch;
import kr.ansimzip.landlord.dto.DefaulterResponse;
import org.junit.jupiter.api.Test;

class DefaulterServiceTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-10-29T05:03:00Z"), ClockConfig.SEOUL);

    private static DefaulterService service(List<Row> rows) {
        return new DefaulterService(() -> rows, CLOCK);
    }

    @Test
    void 일치하면_같은_이름을_모두_돌려주고_상세_주소는_뺀다() {
        DefaulterResponse response =
                service(
                                List.of(
                                        new Row("20260228", "홍길동", "54", "서울 은평구 통일로 1 2층 (불광동)"),
                                        new Row("20250101", "홍 길동", "31", ""),
                                        new Row("20240101", "김철수", "40", "서울 중구 세종대로 1")))
                        .check("홍길동");

        assertThat(response.match()).isEqualTo(DefaulterMatch.MATCHED);
        assertThat(response.items())
                .containsExactly(
                        new DefaulterResponse.Item("홍길동", false, 54, "서울 은평구 불광동"),
                        new DefaulterResponse.Item("홍 길동", false, 31, null));
    }

    @Test
    void 법인은_AGE_0으로_구분하고_나이를_보내지_않는다() {
        DefaulterResponse response =
                service(List.of(new Row("20260228", "(주)회사 (대표자)", "0", "경기 수원시 장안구 정조로 1")))
                        .check("대표자");

        assertThat(response.items())
                .containsExactly(
                        new DefaulterResponse.Item("(주)회사 (대표자)", true, null, "경기 수원시 장안구"));
    }

    @Test
    void 기준일은_일치한_행이_아니라_명단_전체의_가장_늦은_값이다() {
        DefaulterResponse response =
                service(
                                List.of(
                                        new Row("20240101", "홍길동", "54", null),
                                        new Row("20260228", "김철수", "40", null),
                                        new Row("20250101", "이영희", "41", null)))
                        .check("홍길동");

        assertThat(response.baseDate()).isEqualTo(LocalDate.of(2026, 2, 28));
    }

    @Test
    void 일치가_없으면_NOT_MATCHED와_기준일과_빈_목록() {
        DefaulterResponse response =
                service(List.of(new Row("20260228", "김철수", "40", null))).check("홍길동");

        assertThat(response.match()).isEqualTo(DefaulterMatch.NOT_MATCHED);
        assertThat(response.baseDate()).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(response.checkedAt())
                .isEqualTo(OffsetDateTime.parse("2026-10-29T14:03:00+09:00"));
        assertThat(response.items()).isEmpty();
    }

    @Test
    void 명단을_받지_못하면_없음이_아니라_UNAVAILABLE() {
        DefaulterListClient failing =
                () -> {
                    throw new DefaulterListUnavailableException("HUG 오류 31");
                };

        DefaulterResponse response = new DefaulterService(failing, CLOCK).check("홍길동");

        assertThat(response.match()).isEqualTo(DefaulterMatch.UNAVAILABLE);
        assertThat(response.baseDate()).isNull();
        assertThat(response.checkedAt())
                .isEqualTo(OffsetDateTime.parse("2026-10-29T14:03:00+09:00"));
        assertThat(response.items()).isEmpty();
    }

    @Test
    void 조회_시각은_초까지만_보낸다() {
        Clock clock = Clock.fixed(Instant.parse("2026-10-29T05:03:00.123456Z"), ClockConfig.SEOUL);
        List<Row> rows = List.of(new Row("20260228", "김철수", "40", null));

        DefaulterResponse response = new DefaulterService(() -> rows, clock).check("홍길동");

        assertThat(response.checkedAt())
                .isEqualTo(OffsetDateTime.parse("2026-10-29T14:03:00+09:00"));
    }

    @Test
    void 기준일을_하나도_읽지_못하면_UNAVAILABLE() {
        DefaulterResponse response =
                service(
                                List.of(
                                        new Row("20261399", "홍길동", "54", null),
                                        new Row(null, "김철수", "40", null)))
                        .check("김영수");

        assertThat(response.match()).isEqualTo(DefaulterMatch.UNAVAILABLE);
    }
}
