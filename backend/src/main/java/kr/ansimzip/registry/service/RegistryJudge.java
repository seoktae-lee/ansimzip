package kr.ansimzip.registry.service;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import kr.ansimzip.registry.domain.CheckResult;
import kr.ansimzip.registry.domain.OwnerNameMatch;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import kr.ansimzip.registry.domain.RegistrySnapshot;
import kr.ansimzip.registry.dto.RegistryCheckResponse;
import kr.ansimzip.registry.parser.MortgageItem;
import kr.ansimzip.registry.parser.RegistryParseResult;
import kr.ansimzip.registry.parser.RegistryPdfParser;
import kr.ansimzip.registry.parser.RegistrySource;
import kr.ansimzip.registry.parser.RestrictionItem;

/**
 * 파서 결과 + 사용자가 넣은 값 → 카드 4개 (API.md 8-7 "카드별 result 규칙"). 저장 · 외부 호출 없는 순수 함수.
 *
 * <p>두 단계로 나눈다. {@link #snapshot} 은 PDF 에서 판단에 필요한 값만 뽑고(실명은 여기서 대조 · 해시하고 버린다), {@link #respond} 는
 * 그 값으로 카드를 만든다. 저장한 결과를 다시 읽을 때도 {@link #respond} 를 써서 처음 본 결과와 어긋나지 않는다.
 *
 * <p>잔금 전 · 전입 다음 날은 저장한 계약 전 결과({@code base})와 접수번호로 비교한다(isNew · 코랄).
 */
public final class RegistryJudge {

    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");
    private static final Pattern NOT_DIGIT = Pattern.compile("[^0-9]");

    private RegistryJudge() {}

    /** 저장하지 않는 흐름(비로그인 계약 전): 해시 없이 카드만 만든다. */
    public static RegistryCheckResponse judge(RegistryParseResult parsed, Input input) {
        return respond(snapshot(parsed, input, null), null, null, null);
    }

    /**
     * 파서 결과에서 판단에 필요한 값만 뽑는다.
     *
     * @param input 집주인 이름은 대조에만 쓰고 결과에 넣지 않는다
     * @param hasher null 이면 이름을 해시하지 않는다(저장하지 않는 흐름)
     */
    public static RegistrySnapshot snapshot(
            RegistryParseResult parsed, Input input, OwnerNameHasher hasher) {
        RegistrySource summary = parsed.summary();
        RegistrySource body = parsed.body();
        // 값마다 읽는 곳 (API.md 8-7 표): 본문 우선, 본문에 없으면 요약
        RegistrySource main = body != null ? body : summary;

        List<String> names = ownerNames(main, summary);
        OffsetDateTime issuedAt =
                main.issuedAt() != null
                        ? main.issuedAt()
                        : summary == null ? null : summary.issuedAt();
        return new RegistrySnapshot(
                input.purpose(),
                issuedAt,
                body != null && Boolean.TRUE.equals(body.pendingApplication()),
                Boolean.TRUE.equals(main.hasTrust()),
                hasher == null ? List.of() : names.stream().map(hasher::hash).distinct().toList(),
                nameMatch(names, input.landlordName()),
                body == null ? null : body.ownerTransferReceiptNos(),
                addressMatches(main, input),
                differs(summary, body, RegistrySource::mortgages, MortgageItem::receiptNo),
                differs(summary, body, RegistrySource::restrictions, RestrictionItem::receiptNo),
                union(summary, body, RegistrySource::mortgages, MortgageItem::receiptNo),
                union(summary, body, RegistrySource::restrictions, RestrictionItem::receiptNo),
                hasher == null || parsed.uniqueNo() == null
                        ? null
                        : hasher.hashUniqueNo(parsed.uniqueNo()));
    }

    /**
     * 카드 4개를 만든다. 잔금 전 · 전입 다음 날이고 {@code base} 가 있으면 비교한다.
     *
     * @param saved 저장한 결과면 id · 저장 시각, 아니면 null
     * @param base 비교 기준(같은 사용자의 계약 전 결과). 계약 전이거나 기준이 없으면 null
     * @param contractDate 새 근저당이 계약일 이후인지(코랄) 보는 날짜. 모르면 null
     */
    public static RegistryCheckResponse respond(
            RegistrySnapshot s, Saved saved, Saved base, LocalDate contractDate) {
        boolean beforeContract = s.purpose() == RegistryCheckPurpose.BEFORE_CONTRACT;
        RegistrySnapshot b = beforeContract || base == null ? null : base.snapshot();

        // ── 상세주소 ──
        var address =
                new RegistryCheckResponse.Address(
                        s.addressMatched() ? CheckResult.NO_ISSUE : CheckResult.NEEDS_CHECK,
                        s.addressMatched());

        // ── 집주인 · 소유권 ──
        Boolean ownerChanged = b == null ? null : ownerChanged(s, b);
        // 잔금 전 · 전입 다음 날은 이름을 받지 않으므로 NOT_PROVIDED 만으로 확인 필요를 띄우지 않는다
        boolean nameIssue =
                s.ownerNameMatch() == OwnerNameMatch.NOT_MATCHED
                        || (beforeContract && s.ownerNameMatch() != OwnerNameMatch.MATCHED);
        boolean ownershipIssue = s.hasTrust() || nameIssue || Boolean.TRUE.equals(ownerChanged);
        var ownership =
                new RegistryCheckResponse.Ownership(
                        ownershipIssue ? CheckResult.NEEDS_CHECK : CheckResult.NO_ISSUE,
                        s.ownerNameMatch(),
                        s.hasTrust(),
                        ownerChanged);

        // ── 근저당 ──
        Set<String> baseMortgages =
                b == null ? Set.of() : receiptNos(b.mortgages(), MortgageItem::receiptNo);
        List<MortgageItem> newMortgages =
                s.mortgages().stream().filter(m -> isNew(b, baseMortgages, m.receiptNo())).toList();
        // 금액을 못 읽은 근저당은 합계에서 빠진다. 1건 이상이면 어차피 NEEDS_CHECK 라 화면이 원본 확인을 안내한다
        long total =
                s.mortgages().stream()
                        .map(MortgageItem::maxClaimAmount)
                        .filter(Objects::nonNull)
                        .mapToLong(Long::longValue)
                        .sum();
        var mortgage =
                new RegistryCheckResponse.Mortgage(
                        mortgageResult(s, b, newMortgages, contractDate),
                        s.mortgages().size(),
                        total,
                        newMortgages.size(),
                        s.mortgageSourceMismatch(),
                        s.mortgages().stream()
                                .map(
                                        m ->
                                                new RegistryCheckResponse.MortgageItem(
                                                        m.rankNo(),
                                                        m.receiptDate(),
                                                        m.receiptNo(),
                                                        m.maxClaimAmount(),
                                                        isNew(b, baseMortgages, m.receiptNo())))
                                .toList());

        // ── 압류 · 가압류 · 경매 · 임차권 ──
        Set<String> baseRestrictions =
                b == null ? Set.of() : receiptNos(b.restrictions(), RestrictionItem::receiptNo);
        List<RegistryCheckResponse.RestrictionItem> restrictionItems =
                s.restrictions().stream()
                        .map(
                                r ->
                                        new RegistryCheckResponse.RestrictionItem(
                                                r.type(),
                                                r.section(),
                                                r.rankNo(),
                                                r.receiptDate(),
                                                r.receiptNo(),
                                                isNew(b, baseRestrictions, r.receiptNo())))
                        .toList();
        var restriction =
                new RegistryCheckResponse.Restriction(
                        s.restrictions().isEmpty() && !s.restrictionSourceMismatch()
                                ? CheckResult.NO_ISSUE
                                : CheckResult.NEEDS_CHECK,
                        (int)
                                restrictionItems.stream()
                                        .filter(RegistryCheckResponse.RestrictionItem::isNew)
                                        .count(),
                        s.restrictionSourceMismatch(),
                        restrictionItems);

        List<CheckResult> results =
                List.of(
                        address.result(),
                        ownership.result(),
                        mortgage.result(),
                        restriction.result());
        return new RegistryCheckResponse(
                saved == null ? null : saved.id(),
                s.purpose(),
                s.issuedAt(),
                isStale(s, saved),
                s.pendingApplication(),
                b == null
                        ? null
                        : new RegistryCheckResponse.Base(base.id(), b.purpose(), b.issuedAt()),
                new RegistryCheckResponse.Summary(
                        count(results, CheckResult.NEEDS_CHECK),
                        count(results, CheckResult.VIOLATION)),
                address,
                ownership,
                mortgage,
                restriction,
                saved == null ? null : saved.createdAt());
    }

    /**
     * 계약 전: 1건 이상이면 확인 필요. 잔금 전 · 전입 다음 날: 계약일 이후 접수된 새 근저당은 특약 위반 소지(코랄), 그 밖의 새 근저당은 확인 필요. 비교
     * 기준이 없으면 새 것인지 알 수 없어서 계약 전과 같은 규칙을 쓴다.
     */
    private static CheckResult mortgageResult(
            RegistrySnapshot s,
            RegistrySnapshot base,
            List<MortgageItem> newMortgages,
            LocalDate contractDate) {
        if (base == null) {
            return s.mortgages().isEmpty() && !s.mortgageSourceMismatch()
                    ? CheckResult.NO_ISSUE
                    : CheckResult.NEEDS_CHECK;
        }
        boolean violation =
                contractDate != null
                        && newMortgages.stream()
                                .anyMatch(
                                        m ->
                                                m.receiptDate() != null
                                                        && !m.receiptDate().isBefore(contractDate));
        if (violation) {
            return CheckResult.VIOLATION;
        }
        // 접수번호를 못 읽은 근저당은 새 것인지 알 수 없다. 새 것으로 세지는 않지만 "특이사항 없음"으로 두지도 않는다
        boolean unknown = s.mortgages().stream().anyMatch(m -> m.receiptNo() == null);
        return newMortgages.isEmpty() && !unknown && !s.mortgageSourceMismatch()
                ? CheckResult.NO_ISSUE
                : CheckResult.NEEDS_CHECK;
    }

    /**
     * 소유권 등기 접수번호 중 기준에 없던 것이 생겼으면 바뀐 것. 본문이 없거나(null) 본문은 있는데 번호를 하나도 못 읽었으면(빈 목록) 모르는 것으로 보고 이름
     * 해시로 본다. 그것도 없으면 null(모름).
     *
     * <p>이름 해시는 하나라도 겹치면 안 바뀐 것으로 본다. 그래서 공동 소유자 중 일부만 바뀌면 놓친다. 요약만 있는 PDF 에서만 쓰는 길이라 받아들인다.
     */
    static Boolean ownerChanged(RegistrySnapshot s, RegistrySnapshot base) {
        if (known(s.ownerTransferReceiptNos()) && known(base.ownerTransferReceiptNos())) {
            return !base.ownerTransferReceiptNos().containsAll(s.ownerTransferReceiptNos());
        }
        if (!s.ownerNameHashes().isEmpty() && !base.ownerNameHashes().isEmpty()) {
            return s.ownerNameHashes().stream().noneMatch(base.ownerNameHashes()::contains);
        }
        return null;
    }

    private static boolean known(List<String> receiptNos) {
        return receiptNos != null && !receiptNos.isEmpty();
    }

    /** 잔금 전 · 전입 다음 날은 그날 뗀 등기부여야 한다. 시각이 없는 발급본도 있어서 날짜로만 본다 (8-7 isStale). */
    private static boolean isStale(RegistrySnapshot s, Saved saved) {
        if (s.purpose() == RegistryCheckPurpose.BEFORE_CONTRACT || saved == null) {
            return false;
        }
        if (s.issuedAt() == null) {
            return true;
        }
        return !s.issuedAt()
                .atZoneSameInstant(SEOUL)
                .toLocalDate()
                .equals(saved.createdAt().atZoneSameInstant(SEOUL).toLocalDate());
    }

    /** 접수번호를 못 읽은 항목은 새 것인지 알 수 없어 새 것으로 세지 않는다. 대신 카드를 확인 필요로 둔다({@link #mortgageResult}). */
    private static boolean isNew(RegistrySnapshot base, Set<String> baseNos, String receiptNo) {
        return base != null && receiptNo != null && !baseNos.contains(receiptNo);
    }

    private static <T> Set<String> receiptNos(List<T> items, Function<T, String> key) {
        return items.stream().map(key).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    private static int count(List<CheckResult> results, CheckResult target) {
        return (int) results.stream().filter(r -> r == target).count();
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

    private static List<String> ownerNames(RegistrySource main, RegistrySource summary) {
        List<String> names = new ArrayList<>(main.ownerNames());
        if (summary != null && summary != main) {
            names.addAll(summary.ownerNames());
        }
        return names;
    }

    private static OwnerNameMatch nameMatch(List<String> names, String landlordName) {
        if (isBlank(landlordName)) {
            return OwnerNameMatch.NOT_PROVIDED;
        }
        String wanted = normalize(landlordName);
        // 공동 소유면 한 명이라도 같으면 MATCHED (8-7 owner-match 규칙과 같게)
        return names.stream().map(RegistryJudge::normalize).anyMatch(wanted::equals)
                ? OwnerNameMatch.MATCHED
                : OwnerNameMatch.NOT_MATCHED;
    }

    private static <T> List<T> union(
            RegistrySource summary,
            RegistrySource body,
            Function<RegistrySource, List<T>> list,
            Function<T, String> key) {
        Map<String, T> out = new LinkedHashMap<>();
        // 요약을 먼저 넣는다(요약이 있으면 요약 우선). 본문에만 있는 항목은 뒤에 붙인다
        for (RegistrySource s : new RegistrySource[] {summary, body}) {
            if (s != null) {
                for (T item : list.apply(s)) {
                    // 접수번호를 못 읽은 항목끼리 "null" 하나로 합쳐지지 않게, 그때는 값 전체로 같은지 본다
                    String k = key.apply(item);
                    out.putIfAbsent(k != null ? "no:" + k : "item:" + item, item);
                }
            }
        }
        return List.copyOf(out.values());
    }

    private static <T> boolean differs(
            RegistrySource summary,
            RegistrySource body,
            Function<RegistrySource, List<T>> list,
            Function<T, String> key) {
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

    /** 저장한 결과의 id · 저장 시각 · 값. 비교 기준(base)으로도 쓴다. */
    public record Saved(long id, OffsetDateTime createdAt, RegistrySnapshot snapshot) {}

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
