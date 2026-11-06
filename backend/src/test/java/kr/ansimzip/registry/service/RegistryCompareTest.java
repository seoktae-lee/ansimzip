package kr.ansimzip.registry.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import kr.ansimzip.registry.domain.CheckResult;
import kr.ansimzip.registry.domain.OwnerNameMatch;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import kr.ansimzip.registry.domain.RegistrySnapshot;
import kr.ansimzip.registry.dto.RegistryCheckResponse;
import kr.ansimzip.registry.parser.MortgageItem;
import kr.ansimzip.registry.parser.RegistrySection;
import kr.ansimzip.registry.parser.RestrictionItem;
import kr.ansimzip.registry.parser.RestrictionType;
import org.junit.jupiter.api.Test;

/** 잔금 전 · 전입 다음 날 비교 규칙 (API.md 8-7 isNew · isOwnerChanged · isStale · 코랄). 값은 모두 가짜다. */
class RegistryCompareTest {

    private static final LocalDate CONTRACT_DATE = LocalDate.of(2026, 10, 20);
    private static final OffsetDateTime BASE_ISSUED =
            OffsetDateTime.parse("2026-10-18T14:00:00+09:00");
    private static final OffsetDateTime TODAY_ISSUED =
            OffsetDateTime.parse("2026-11-29T08:12:00+09:00");
    private static final OffsetDateTime TODAY_SAVED =
            OffsetDateTime.parse("2026-11-29T08:13:00+09:00");

    private static final MortgageItem OLD_MORTGAGE =
            new MortgageItem("1", LocalDate.of(2021, 10, 1), "161941", 36_000_000L);

    @Test
    void 계약_전에_있던_근저당만_있으면_특이사항_없음() {
        var result = afterMoveIn(List.of(OLD_MORTGAGE), List.of());

        assertThat(result.mortgage().result()).isEqualTo(CheckResult.NO_ISSUE);
        assertThat(result.mortgage().count()).isEqualTo(1);
        assertThat(result.mortgage().newCount()).isZero();
        assertThat(result.mortgage().items().getFirst().isNew()).isFalse();
        assertThat(result.base().id()).isEqualTo(33);
        assertThat(result.base().purpose()).isEqualTo(RegistryCheckPurpose.BEFORE_CONTRACT);
        assertThat(result.summary().violationCount()).isZero();
    }

    @Test
    void 계약일_이후_접수된_새_근저당은_특약_위반_소지() {
        var fresh = new MortgageItem("2", LocalDate.of(2026, 11, 28), "200001", 50_000_000L);

        var result = afterMoveIn(List.of(OLD_MORTGAGE, fresh), List.of());

        assertThat(result.mortgage().result()).isEqualTo(CheckResult.VIOLATION);
        assertThat(result.mortgage().newCount()).isEqualTo(1);
        assertThat(result.mortgage().items().get(1).isNew()).isTrue();
        assertThat(result.summary().violationCount()).isEqualTo(1);
    }

    @Test
    void 계약일_당일_접수도_위반_소지() {
        var sameDay = new MortgageItem("2", CONTRACT_DATE, "200001", 50_000_000L);

        assertThat(afterMoveIn(List.of(sameDay), List.of()).mortgage().result())
                .isEqualTo(CheckResult.VIOLATION);
    }

    @Test
    void 계약일_전에_접수됐지만_계약_전_등기부에_없던_근저당은_확인_필요() {
        var earlier = new MortgageItem("2", LocalDate.of(2026, 10, 19), "200001", 50_000_000L);

        assertThat(afterMoveIn(List.of(earlier), List.of()).mortgage().result())
                .isEqualTo(CheckResult.NEEDS_CHECK);
    }

    @Test
    void 계약일을_모르면_새_근저당은_확인_필요로만() {
        var fresh = new MortgageItem("2", LocalDate.of(2026, 11, 28), "200001", 50_000_000L);

        var result =
                RegistryJudge.respond(
                        snapshot(RegistryCheckPurpose.AFTER_MOVE_IN, List.of(fresh), List.of()),
                        saved(41, TODAY_SAVED, null),
                        base(),
                        null);

        assertThat(result.mortgage().result()).isEqualTo(CheckResult.NEEDS_CHECK);
    }

    @Test
    void 새_가압류는_isNew_로_표시하고_확인_필요() {
        var seizure =
                new RestrictionItem(
                        RestrictionType.PROVISIONAL_SEIZURE,
                        RegistrySection.GAP,
                        "4",
                        LocalDate.of(2026, 10, 24),
                        "5636");

        var result = afterMoveIn(List.of(OLD_MORTGAGE), List.of(seizure));

        assertThat(result.restriction().result()).isEqualTo(CheckResult.NEEDS_CHECK);
        assertThat(result.restriction().newCount()).isEqualTo(1);
        assertThat(result.restriction().items().getFirst().isNew()).isTrue();
    }

    @Test
    void 비교_기준이_있어도_접수번호를_못_읽은_근저당이_있으면_확인_필요() {
        var unreadable = new MortgageItem("2", null, null, 50_000_000L);

        var result = afterMoveIn(List.of(OLD_MORTGAGE, unreadable), List.of());

        // 새 것인지 모르니 새 것으로 세지는 않지만, 특이사항 없음으로 두지도 않는다
        assertThat(result.mortgage().newCount()).isZero();
        assertThat(result.mortgage().items().get(1).isNew()).isFalse();
        assertThat(result.mortgage().result()).isEqualTo(CheckResult.NEEDS_CHECK);
    }

    @Test
    void 소유권_접수번호를_못_읽으면_모름으로_보고_이름_해시로_넘어간다() {
        // 본문은 있는데 번호를 하나도 못 읽음(빈 목록) + 이름이 바뀜 → 바뀜
        var current =
                withNames(
                        withTransfer(
                                snapshot(RegistryCheckPurpose.BEFORE_BALANCE, List.of(), List.of()),
                                List.of()),
                        List.of("new-owner-hash"));
        assertThat(RegistryJudge.ownerChanged(current, base().snapshot())).isTrue();

        // 기준 쪽만 번호를 못 읽음 + 이름 그대로 → 안 바뀜
        var emptyBase = withTransfer(base().snapshot(), List.of());
        var same =
                withTransfer(
                        snapshot(RegistryCheckPurpose.BEFORE_BALANCE, List.of(), List.of()),
                        List.of("1000", "3000"));
        assertThat(RegistryJudge.ownerChanged(same, emptyBase)).isFalse();

        // 번호도 이름도 모르면 null(모름)
        var nothing = withNames(withTransfer(same, List.of()), List.of());
        assertThat(RegistryJudge.ownerChanged(nothing, emptyBase)).isNull();
    }

    @Test
    void 소유권_등기_접수번호가_늘면_소유자_바뀜() {
        var changed =
                withTransfer(
                        snapshot(RegistryCheckPurpose.BEFORE_BALANCE, List.of(), List.of()),
                        List.of("1000", "3000"));

        var result =
                RegistryJudge.respond(changed, saved(41, TODAY_SAVED, null), base(), CONTRACT_DATE);

        assertThat(result.ownership().isOwnerChanged()).isTrue();
        assertThat(result.ownership().result()).isEqualTo(CheckResult.NEEDS_CHECK);
    }

    @Test
    void 잔금_전에는_이름을_안_넣어도_소유권이_그대로면_특이사항_없음() {
        var result = afterMoveIn(List.of(), List.of());

        assertThat(result.ownership().ownerNameMatch()).isEqualTo(OwnerNameMatch.NOT_PROVIDED);
        assertThat(result.ownership().isOwnerChanged()).isFalse();
        assertThat(result.ownership().result()).isEqualTo(CheckResult.NO_ISSUE);
    }

    @Test
    void 본문이_없어_접수번호를_모르면_이름_해시로_본다() {
        var noBody =
                withTransfer(
                        snapshot(RegistryCheckPurpose.AFTER_MOVE_IN, List.of(), List.of()), null);
        var otherOwner =
                new RegistrySnapshot(
                        noBody.purpose(),
                        noBody.issuedAt(),
                        false,
                        false,
                        List.of("other-hash"),
                        OwnerNameMatch.NOT_PROVIDED,
                        null,
                        true,
                        false,
                        false,
                        List.of(),
                        List.of());

        assertThat(RegistryJudge.ownerChanged(noBody, base().snapshot())).isFalse();
        assertThat(RegistryJudge.ownerChanged(otherOwner, base().snapshot())).isTrue();
    }

    @Test
    void 오늘_뗀_등기부가_아니면_isStale() {
        var yesterday =
                new RegistrySnapshot(
                        RegistryCheckPurpose.AFTER_MOVE_IN,
                        OffsetDateTime.parse("2026-11-28T23:59:00+09:00"),
                        false,
                        false,
                        List.of("owner-hash"),
                        OwnerNameMatch.NOT_PROVIDED,
                        List.of("1000"),
                        true,
                        false,
                        false,
                        List.of(),
                        List.of());

        assertThat(afterMoveIn(List.of(), List.of()).isStale()).isFalse();
        assertThat(
                        RegistryJudge.respond(yesterday, saved(41, TODAY_SAVED, null), base(), null)
                                .isStale())
                .isTrue();
    }

    @Test
    void 계약_전_결과가_없으면_비교하지_않고_계약_전_규칙으로() {
        var result =
                RegistryJudge.respond(
                        snapshot(
                                RegistryCheckPurpose.BEFORE_BALANCE,
                                List.of(OLD_MORTGAGE),
                                List.of()),
                        saved(41, TODAY_SAVED, null),
                        null,
                        CONTRACT_DATE);

        assertThat(result.base()).isNull();
        assertThat(result.ownership().isOwnerChanged()).isNull();
        assertThat(result.mortgage().newCount()).isZero();
        assertThat(result.mortgage().result()).isEqualTo(CheckResult.NEEDS_CHECK);
    }

    @Test
    void 계약_전_결과는_기준을_줘도_비교하지_않는다() {
        var result =
                RegistryJudge.respond(
                        withPurpose(base().snapshot(), RegistryCheckPurpose.BEFORE_CONTRACT),
                        saved(50, TODAY_SAVED, null),
                        base(),
                        CONTRACT_DATE);

        assertThat(result.base()).isNull();
        assertThat(result.isStale()).isFalse();
        assertThat(result.ownership().isOwnerChanged()).isNull();
    }

    private static RegistryCheckResponse afterMoveIn(
            List<MortgageItem> mortgages, List<RestrictionItem> restrictions) {
        return RegistryJudge.respond(
                snapshot(RegistryCheckPurpose.AFTER_MOVE_IN, mortgages, restrictions),
                saved(41, TODAY_SAVED, null),
                base(),
                CONTRACT_DATE);
    }

    private static RegistryJudge.Saved base() {
        var s =
                new RegistrySnapshot(
                        RegistryCheckPurpose.BEFORE_CONTRACT,
                        BASE_ISSUED,
                        false,
                        false,
                        List.of("owner-hash"),
                        OwnerNameMatch.MATCHED,
                        List.of("1000"),
                        true,
                        false,
                        false,
                        List.of(OLD_MORTGAGE),
                        List.of());
        return saved(33, BASE_ISSUED, s);
    }

    private static RegistryJudge.Saved saved(
            long id, OffsetDateTime createdAt, RegistrySnapshot s) {
        return new RegistryJudge.Saved(id, createdAt, s);
    }

    private static RegistrySnapshot snapshot(
            RegistryCheckPurpose purpose,
            List<MortgageItem> mortgages,
            List<RestrictionItem> restrictions) {
        return new RegistrySnapshot(
                purpose,
                TODAY_ISSUED,
                false,
                false,
                List.of("owner-hash"),
                OwnerNameMatch.NOT_PROVIDED,
                List.of("1000"),
                true,
                false,
                false,
                mortgages,
                restrictions);
    }

    private static RegistrySnapshot withTransfer(RegistrySnapshot s, List<String> transferNos) {
        return new RegistrySnapshot(
                s.purpose(),
                s.issuedAt(),
                s.pendingApplication(),
                s.hasTrust(),
                s.ownerNameHashes(),
                s.ownerNameMatch(),
                transferNos,
                s.addressMatched(),
                s.mortgageSourceMismatch(),
                s.restrictionSourceMismatch(),
                s.mortgages(),
                s.restrictions());
    }

    private static RegistrySnapshot withNames(RegistrySnapshot s, List<String> nameHashes) {
        return new RegistrySnapshot(
                s.purpose(),
                s.issuedAt(),
                s.pendingApplication(),
                s.hasTrust(),
                nameHashes,
                s.ownerNameMatch(),
                s.ownerTransferReceiptNos(),
                s.addressMatched(),
                s.mortgageSourceMismatch(),
                s.restrictionSourceMismatch(),
                s.mortgages(),
                s.restrictions());
    }

    private static RegistrySnapshot withPurpose(RegistrySnapshot s, RegistryCheckPurpose p) {
        return new RegistrySnapshot(
                p,
                s.issuedAt(),
                s.pendingApplication(),
                s.hasTrust(),
                s.ownerNameHashes(),
                s.ownerNameMatch(),
                s.ownerTransferReceiptNos(),
                s.addressMatched(),
                s.mortgageSourceMismatch(),
                s.restrictionSourceMismatch(),
                s.mortgages(),
                s.restrictions());
    }
}
