package kr.ansimzip.registry.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import kr.ansimzip.registry.domain.CheckResult;
import kr.ansimzip.registry.domain.OwnerNameMatch;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import kr.ansimzip.registry.dto.RegistryCheckResponse;
import kr.ansimzip.registry.parser.MortgageItem;
import kr.ansimzip.registry.parser.RegistryParseResult;
import kr.ansimzip.registry.parser.RegistryPdfParser;
import kr.ansimzip.registry.parser.RegistrySection;
import kr.ansimzip.registry.parser.RegistrySource;
import kr.ansimzip.registry.parser.RestrictionItem;
import kr.ansimzip.registry.parser.RestrictionType;
import org.junit.jupiter.api.Test;

/** 판정 규칙 (API.md 8-7 카드별 result). 값은 모두 가짜다. */
class RegistryJudgeTest {

    private static final OffsetDateTime ISSUED = OffsetDateTime.parse("2026-10-18T14:00:00+09:00");
    private static final String JIBUN = "서울특별시 가나구 다라동 12-3 가나빌라";

    @Test
    void 아무것도_없고_주소_이름이_같으면_모두_특이사항_없음() {
        var result =
                RegistryJudge.judge(
                        only(body(List.of(), List.of(), false)), input("홍길동", "", "302"));

        assertThat(result.address().result()).isEqualTo(CheckResult.NO_ISSUE);
        assertThat(result.address().isMatched()).isTrue();
        assertThat(result.ownership().ownerNameMatch()).isEqualTo(OwnerNameMatch.MATCHED);
        assertThat(result.ownership().result()).isEqualTo(CheckResult.NO_ISSUE);
        assertThat(result.mortgage().result()).isEqualTo(CheckResult.NO_ISSUE);
        assertThat(result.restriction().result()).isEqualTo(CheckResult.NO_ISSUE);
        assertThat(result.summary().needsCheckCount()).isZero();
        assertThat(result.id()).isNull();
        assertThat(result.base()).isNull();
    }

    @Test
    void 이름은_공백을_무시하고_비교하고_다르면_확인_필요() {
        var same =
                RegistryJudge.judge(
                        only(body(List.of(), List.of(), false)), input(" 홍 길동 ", "", "302"));
        var other =
                RegistryJudge.judge(
                        only(body(List.of(), List.of(), false)), input("김철수", "", "302"));

        assertThat(same.ownership().ownerNameMatch()).isEqualTo(OwnerNameMatch.MATCHED);
        assertThat(other.ownership().ownerNameMatch()).isEqualTo(OwnerNameMatch.NOT_MATCHED);
        assertThat(other.ownership().result()).isEqualTo(CheckResult.NEEDS_CHECK);
    }

    @Test
    void 신탁이_있으면_이름이_같아도_확인_필요() {
        var result =
                RegistryJudge.judge(
                        only(body(List.of(), List.of(), true)), input("홍길동", "", "302"));

        assertThat(result.ownership().hasTrust()).isTrue();
        assertThat(result.ownership().result()).isEqualTo(CheckResult.NEEDS_CHECK);
    }

    @Test
    void 호는_호_글자와_공백을_무시하고_다르면_확인_필요() {
        var withSuffix =
                RegistryJudge.judge(
                        only(body(List.of(), List.of(), false)), input("홍길동", "", " 302호"));
        var other =
                RegistryJudge.judge(
                        only(body(List.of(), List.of(), false)), input("홍길동", "", "303"));
        var noAddress =
                RegistryJudge.judge(
                        only(body(List.of(), List.of(), false)),
                        new RegistryJudge.Input(
                                RegistryCheckPurpose.BEFORE_CONTRACT, "홍길동", null, null, "302"));

        assertThat(withSuffix.address().isMatched()).isTrue();
        assertThat(other.address().result()).isEqualTo(CheckResult.NEEDS_CHECK);
        assertThat(noAddress.address().result()).isEqualTo(CheckResult.NEEDS_CHECK);
    }

    @Test
    void 근저당과_압류가_1건_이상이면_확인_필요이고_합계를_더한다() {
        var result =
                RegistryJudge.judge(
                        only(
                                body(
                                        List.of(
                                                mortgage("3", "1111", 50_000_000L),
                                                mortgage("5", "2222", 20_000_000L)),
                                        List.of(seizure("4", "3333")),
                                        false)),
                        input("홍길동", "", "302"));

        assertThat(result.mortgage().result()).isEqualTo(CheckResult.NEEDS_CHECK);
        assertThat(result.mortgage().count()).isEqualTo(2);
        assertThat(result.mortgage().maxClaimTotal()).isEqualTo(70_000_000L);
        assertThat(result.restriction().result()).isEqualTo(CheckResult.NEEDS_CHECK);
        assertThat(result.restriction().items())
                .singleElement()
                .satisfies(
                        r -> {
                            assertThat(r.section()).isEqualTo(RegistrySection.GAP);
                            assertThat(r.isNew()).isFalse();
                        });
        assertThat(result.summary().needsCheckCount()).isEqualTo(2);
    }

    @Test
    void 요약과_본문이_다르면_합집합을_보여주고_확인_필요() {
        RegistrySource summary =
                source(
                        RegistrySource.Origin.SUMMARY,
                        List.of(),
                        List.of(seizure("4", "3333")),
                        false);
        RegistrySource body =
                source(
                        RegistrySource.Origin.BODY,
                        List.of(),
                        List.of(seizure("4", "3333"), seizure("6", "4444")),
                        false);

        var result =
                RegistryJudge.judge(
                        new RegistryParseResult(summary, body), input("홍길동", "", "302"));

        assertThat(result.restriction().isSourceMismatch()).isTrue();
        assertThat(result.restriction().items())
                .extracting(RegistryCheckResponse.RestrictionItem::receiptNo)
                .containsExactly("3333", "4444");
        assertThat(result.mortgage().isSourceMismatch()).isFalse();
    }

    @Test
    void 접수번호를_못_읽은_근저당_둘을_하나로_합치지_않는다() {
        RegistrySource summary =
                source(
                        RegistrySource.Origin.SUMMARY,
                        List.of(mortgage("1", null, 10_000_000L), mortgage("2", null, 20_000_000L)),
                        List.of(),
                        false);
        RegistrySource body =
                source(
                        RegistrySource.Origin.BODY,
                        List.of(mortgage("1", null, 10_000_000L), mortgage("2", null, 20_000_000L)),
                        List.of(),
                        false);

        var result =
                RegistryJudge.judge(
                        new RegistryParseResult(summary, body), input("홍길동", "", "302"));

        // 요약 · 본문에 같은 항목이 있으면 하나로, 서로 다른 항목은 따로 센다
        assertThat(result.mortgage().count()).isEqualTo(2);
        assertThat(result.mortgage().maxClaimTotal()).isEqualTo(30_000_000L);
    }

    @Test
    void 지번은_법정동과_번지만_뽑고_도로명은_무시한다() {
        assertThat(RegistryPdfParser.jibunKey("[집합건물] 서울특별시 가나구 다라동 12-3 가나빌라 제3층 제302호"))
                .isEqualTo("다라동 12-3");
        assertThat(RegistryPdfParser.jibunKey("인천광역시 마바구 사아동 278-5외 2필지")).isEqualTo("사아동 278-5");
        assertThat(RegistryPdfParser.jibunKey("서울특별시 가나구 다라로17나길 41")).isNull();
    }

    // ── 가짜 값 ──

    private static RegistryJudge.Input input(String name, String dong, String ho) {
        return new RegistryJudge.Input(RegistryCheckPurpose.BEFORE_CONTRACT, name, JIBUN, dong, ho);
    }

    private static RegistryParseResult only(RegistrySource body) {
        return new RegistryParseResult(null, body);
    }

    private static RegistrySource body(
            List<MortgageItem> m, List<RestrictionItem> r, boolean trust) {
        return source(RegistrySource.Origin.BODY, m, r, trust);
    }

    private static RegistrySource source(
            RegistrySource.Origin origin,
            List<MortgageItem> m,
            List<RestrictionItem> r,
            boolean trust) {
        return new RegistrySource(
                origin,
                ISSUED,
                true,
                false,
                trust,
                1,
                "다라동 12-3",
                null,
                "302",
                List.of("홍길동"),
                List.of("1000"),
                m,
                r,
                Map.of(),
                Map.of(),
                Map.of());
    }

    private static MortgageItem mortgage(String rank, String receiptNo, Long amount) {
        return new MortgageItem(rank, LocalDate.of(2024, 1, 2), receiptNo, amount);
    }

    private static RestrictionItem seizure(String rank, String receiptNo) {
        return new RestrictionItem(
                RestrictionType.SEIZURE,
                RegistrySection.GAP,
                rank,
                LocalDate.of(2025, 3, 4),
                receiptNo);
    }
}
