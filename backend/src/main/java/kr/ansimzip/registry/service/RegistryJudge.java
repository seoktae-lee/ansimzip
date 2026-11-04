package kr.ansimzip.registry.service;

import java.text.Normalizer;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import kr.ansimzip.registry.domain.CheckResult;
import kr.ansimzip.registry.domain.OwnerNameMatch;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import kr.ansimzip.registry.dto.RegistryCheckResponse;
import kr.ansimzip.registry.parser.MortgageItem;
import kr.ansimzip.registry.parser.RegistryParseResult;
import kr.ansimzip.registry.parser.RegistryPdfParser;
import kr.ansimzip.registry.parser.RegistrySource;
import kr.ansimzip.registry.parser.RestrictionItem;

/**
 * 파서 결과 + 사용자가 넣은 값 → 카드 4개 (API.md 8-7 "카드별 result 규칙"). 저장 · 외부 호출 없는 순수 함수.
 *
 * <p>계약 전(비교 기준 없음)만 다룬다. 잔금 전 · 전입 다음 날 비교(isNew · 코랄)는 저장(V5)과 함께 붙인다.
 */
public final class RegistryJudge {

    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern NOT_DIGIT = Pattern.compile("[^0-9]");

    private RegistryJudge() {}

    /**
     * @param input 집주인 이름은 대조에만 쓰고 결과에 넣지 않는다
     */
    public static RegistryCheckResponse judge(RegistryParseResult parsed, Input input) {
        RegistrySource summary = parsed.summary();
        RegistrySource body = parsed.body();
        // 값마다 읽는 곳 (API.md 8-7 표): 본문 우선, 본문에 없으면 요약
        RegistrySource main = body != null ? body : summary;

        // ── 상세주소 ──
        boolean addressMatched = addressMatches(main, input);
        var address =
                new RegistryCheckResponse.Address(
                        addressMatched ? CheckResult.NO_ISSUE : CheckResult.NEEDS_CHECK,
                        addressMatched);

        // ── 집주인 · 소유권 ──
        boolean hasTrust = Boolean.TRUE.equals(main.hasTrust());
        OwnerNameMatch nameMatch = nameMatch(main, summary, input.landlordName());
        boolean ownershipOk = !hasTrust && nameMatch == OwnerNameMatch.MATCHED;
        var ownership =
                new RegistryCheckResponse.Ownership(
                        ownershipOk ? CheckResult.NO_ISSUE : CheckResult.NEEDS_CHECK,
                        nameMatch,
                        hasTrust,
                        null);

        // ── 근저당 · 압류: 요약이 있으면 요약, 둘 다 있으면 접수번호로 대조하고 다르면 합집합 ──
        List<MortgageItem> mortgages =
                union(summary, body, RegistrySource::mortgages, MortgageItem::receiptNo);
        boolean mortgageMismatch =
                differs(summary, body, RegistrySource::mortgages, MortgageItem::receiptNo);
        // 금액을 못 읽은 근저당은 합계에서 빠진다. 1건 이상이면 어차피 NEEDS_CHECK 라 화면이 원본 확인을 안내한다
        long total =
                mortgages.stream()
                        .map(MortgageItem::maxClaimAmount)
                        .filter(Objects::nonNull)
                        .mapToLong(Long::longValue)
                        .sum();
        var mortgage =
                new RegistryCheckResponse.Mortgage(
                        mortgages.isEmpty() && !mortgageMismatch
                                ? CheckResult.NO_ISSUE
                                : CheckResult.NEEDS_CHECK,
                        mortgages.size(),
                        total,
                        0,
                        mortgageMismatch,
                        mortgages.stream()
                                .map(
                                        m ->
                                                new RegistryCheckResponse.MortgageItem(
                                                        m.rankNo(),
                                                        m.receiptDate(),
                                                        m.receiptNo(),
                                                        m.maxClaimAmount(),
                                                        false))
                                .toList());

        List<RestrictionItem> restrictions =
                union(summary, body, RegistrySource::restrictions, RestrictionItem::receiptNo);
        boolean restrictionMismatch =
                differs(summary, body, RegistrySource::restrictions, RestrictionItem::receiptNo);
        var restriction =
                new RegistryCheckResponse.Restriction(
                        restrictions.isEmpty() && !restrictionMismatch
                                ? CheckResult.NO_ISSUE
                                : CheckResult.NEEDS_CHECK,
                        0,
                        restrictionMismatch,
                        restrictions.stream()
                                .map(
                                        r ->
                                                new RegistryCheckResponse.RestrictionItem(
                                                        r.type(),
                                                        r.section(),
                                                        r.rankNo(),
                                                        r.receiptDate(),
                                                        r.receiptNo(),
                                                        false))
                                .toList());

        int needsCheck =
                (int)
                        Stream.of(
                                        address.result(),
                                        ownership.result(),
                                        mortgage.result(),
                                        restriction.result())
                                .filter(r -> r == CheckResult.NEEDS_CHECK)
                                .count();
        OffsetDateTime issuedAt =
                main.issuedAt() != null
                        ? main.issuedAt()
                        : summary == null ? null : summary.issuedAt();
        return new RegistryCheckResponse(
                null,
                input.purpose(),
                issuedAt,
                false,
                body != null && Boolean.TRUE.equals(body.pendingApplication()),
                null,
                new RegistryCheckResponse.Summary(needsCheck, 0),
                address,
                ownership,
                mortgage,
                restriction,
                null);
    }

    /** 지번(법정동 + 번지)이 같고, 등기부에 있는 동 · 호가 입력과 같으면 일치. 하나라도 확인 못 하면 불일치로 본다. */
    static boolean addressMatches(RegistrySource registry, Input input) {
        String expected = RegistryPdfParser.jibunKey(input.jibunAddress());
        if (expected == null || registry.jibun() == null || !expected.equals(registry.jibun())) {
            return false;
        }
        if (registry.ho() == null) {
            return false; // 다가구 · 토지처럼 호를 확인 못 하면 확인 필요 (8-7 카드 규칙)
        }
        if (!sameUnit(registry.ho(), input.ho())) {
            return false;
        }
        return registry.dong() == null
                ? isBlank(input.dong())
                : sameUnit(registry.dong(), input.dong());
    }

    /** "502" · "502호" · " 502 " 를 같게 본다. 오피스텔 "A-101" 처럼 숫자 아닌 글자가 있으면 공백만 지우고 비교. */
    private static boolean sameUnit(String registry, String input) {
        if (isBlank(input)) {
            return false;
        }
        String a = normalize(registry).replaceAll("[동호]$", "");
        String b = normalize(input).replaceAll("[동호]$", "");
        if (a.equals(b)) {
            return true;
        }
        String da = NOT_DIGIT.matcher(a).replaceAll("");
        return !da.isEmpty() && da.equals(NOT_DIGIT.matcher(b).replaceAll(""));
    }

    private static OwnerNameMatch nameMatch(
            RegistrySource main, RegistrySource summary, String landlordName) {
        if (isBlank(landlordName)) {
            return OwnerNameMatch.NOT_PROVIDED;
        }
        String wanted = normalize(landlordName);
        List<String> names = new ArrayList<>(main.ownerNames());
        if (summary != null && summary != main) {
            names.addAll(summary.ownerNames());
        }
        // 공동 소유면 한 명이라도 같으면 MATCHED (8-7 owner-match 규칙과 같게)
        return names.stream().map(RegistryJudge::normalize).anyMatch(wanted::equals)
                ? OwnerNameMatch.MATCHED
                : OwnerNameMatch.NOT_MATCHED;
    }

    private static <T> List<T> union(
            RegistrySource summary,
            RegistrySource body,
            java.util.function.Function<RegistrySource, List<T>> list,
            java.util.function.Function<T, String> key) {
        Map<String, T> out = new LinkedHashMap<>();
        // 요약을 먼저 넣는다(요약이 있으면 요약 우선). 본문에만 있는 항목은 뒤에 붙인다
        for (RegistrySource s : new RegistrySource[] {summary, body}) {
            if (s != null) {
                for (T item : list.apply(s)) {
                    out.putIfAbsent(String.valueOf(key.apply(item)), item);
                }
            }
        }
        return List.copyOf(out.values());
    }

    private static <T> boolean differs(
            RegistrySource summary,
            RegistrySource body,
            java.util.function.Function<RegistrySource, List<T>> list,
            java.util.function.Function<T, String> key) {
        if (summary == null || body == null) {
            return false;
        }
        var a = list.apply(summary).stream().map(key).map(String::valueOf).sorted().toList();
        var b = list.apply(body).stream().map(key).map(String::valueOf).sorted().toList();
        return !a.equals(b);
    }

    private static String normalize(String value) {
        return WHITESPACE.matcher(Normalizer.normalize(value, Normalizer.Form.NFC)).replaceAll("");
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /**
     * 사용자가 넣은 값.
     *
     * @param jibunAddress 주소 검색 결과의 지번 주소(예: "서울특별시 은평구 구산동 26-21 벽산홈타운")
     */
    public record Input(
            RegistryCheckPurpose purpose,
            String landlordName,
            String jibunAddress,
            String dong,
            String ho) {

        /** 이름이 로그로 새지 않게 한다. */
        @Override
        public String toString() {
            return "Input[purpose=%s, hasName=%s]".formatted(purpose, !isBlank(landlordName));
        }
    }
}
