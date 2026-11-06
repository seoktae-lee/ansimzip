package kr.ansimzip.registry.parser;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import kr.ansimzip.common.error.ErrorCode;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;

/**
 * 등기사항전부증명서 PDF → 판단에 필요한 값. 저장·업로드·job 과 무관한 순수 함수다.
 *
 * <p>"주요 등기사항 요약" 페이지와 본문(갑구·을구)을 따로 읽어 둘 다 돌려준다. 이름·주민번호·주소·권리자 이름은 결과에 담지 않는다.
 */
public final class RegistryPdfParser {

    private static final ZoneOffset SEOUL = ZoneOffset.ofHours(9);

    private static final Pattern RANK_LINE =
            Pattern.compile("^\\s*(\\d{1,3}(?:-\\d{1,3})?)\\s+(\\d{1,3}\\s*번[가-힣]*|[가-힣()]+)");
    private static final Pattern PURPOSE =
            Pattern.compile(
                    "^(?:\\d+번.*|소유권.*|근저당.*|저당권.*|전세권.*|지상권.*|지역권.*|주택임차권.*|임차권.*"
                            + "|가압류.*|압류.*|가처분.*|강제경매.*|임의경매.*|경매.*|신탁.*|공매.*|가등기.*"
                            + "|.*말소.*|.*변경.*|.*경정.*|.*회복.*)$");
    private static final Pattern CANCEL_REF = Pattern.compile("^(\\d+)번([가-힣]*?)말소");
    private static final Pattern DATE = Pattern.compile("(\\d{4})년(\\d{1,2})월(\\d{1,2})일");
    private static final Pattern RECEIPT_NO = Pattern.compile("제(\\d+)호");
    private static final Pattern MAX_CLAIM = Pattern.compile("채권최고액금([\\d,]+)원");
    private static final Pattern OWNER_WORD = Pattern.compile("소유자|공유자|수탁자");

    /** 본문 "소유자 홍길동 800101-*******"(공백 뺀 글자). 이름 뒤에는 주민·법인번호가 온다. */
    private static final Pattern BODY_OWNER_NAME =
            Pattern.compile("(?:소유자|공유자|수탁자)([가-힣A-Za-z()·]+?)\\d{6}-");

    /** 요약 페이지 "홍길동 (소유자) 800101-*******". */
    private static final Pattern SUMMARY_OWNER_NAME =
            Pattern.compile("([가-힣A-Za-z·]+)\\((?:소유자|공유자)\\)");

    private static final Pattern JIBUN =
            Pattern.compile("([가-힣0-9]+(?:동|리|가))\\s*(\\d+(?:-\\d+)?)(?!\\d)");
    private static final Pattern VIEWED_AT =
            Pattern.compile(
                    "열람일시:(\\d{4})년(\\d{1,2})월(\\d{1,2})일(\\d{1,2})시(\\d{1,2})분(\\d{1,2})초");
    private static final Pattern ISSUED_DATE =
            Pattern.compile("발행일(\\d{4})[/.-](\\d{1,2})[/.-](\\d{1,2})");
    private static final Pattern PRINTED_AT =
            Pattern.compile(
                    "출력일시:(\\d{4})년(\\d{1,2})월(\\d{1,2})일(오전|오후)(\\d{1,2})시(\\d{1,2})분(\\d{1,2})초");
    private static final Pattern DONG =
            Pattern.compile("제\\s*([0-9A-Za-z가-힣]{1,6}?)\\s*동(?=\\s|$)");
    private static final Pattern HO = Pattern.compile("제\\s*([0-9A-Za-z가-힣-]{1,8}?)\\s*호(?=\\s|$)");

    /** 머리글 "고유번호 1101-2006-012345"(공백 뺀 글자). 등기소 4 · 연도 4 · 일련번호 6 자리. */
    private static final Pattern UNIQUE_NO = Pattern.compile("고유번호(\\d{4})-(\\d{4})-(\\d{6})");

    static final int MAX_PAGES = 100;

    private RegistryPdfParser() {}

    public static RegistryParseResult parse(byte[] pdf) {
        if (pdf == null || pdf.length < 5 || !new String(pdf, 0, 5).startsWith("%PDF")) {
            throw new RegistryParseException(ErrorCode.REGISTRY_NOT_PDF);
        }
        List<List<PdfLine>> pages;
        try (PDDocument document = Loader.loadPDF(pdf)) {
            // 등기부는 길어도 수십 쪽. 글자만 많은 큰 PDF 가 작업 스레드를 오래 붙잡지 않게 읽기 전에 막는다
            if (document.getNumberOfPages() > MAX_PAGES) {
                throw new RegistryParseException(ErrorCode.REGISTRY_NOT_REGISTRY);
            }
            pages = StrikeAwareTextExtractor.extract(document);
        } catch (InvalidPasswordException e) {
            // 열람 암호가 걸린 PDF. PDF 는 맞으니 "PDF 아님"이 아니라 "읽지 못함"
            throw new RegistryParseException(ErrorCode.REGISTRY_PARSE_FAILED, e);
        } catch (IOException e) {
            throw new RegistryParseException(ErrorCode.REGISTRY_NOT_PDF, e);
        }

        List<PdfLine> summaryLines = new ArrayList<>();
        List<PdfLine> bodyLines = new ArrayList<>();
        boolean anyText = false;
        for (List<PdfLine> page : pages) {
            boolean isSummary = false;
            for (PdfLine line : page) {
                String c = compact(line.raw());
                anyText |= !c.isEmpty();
                isSummary |= c.contains("주요등기사항요약");
            }
            (isSummary ? summaryLines : bodyLines).addAll(keepRowsTogether(page));
        }
        if (!anyText) {
            throw new RegistryParseException(ErrorCode.REGISTRY_NO_TEXT);
        }

        boolean hasBody = bodyLines.stream().anyMatch(l -> isSectionMarker(compact(l.raw())));
        if (summaryLines.isEmpty() && !hasBody) {
            throw new RegistryParseException(ErrorCode.REGISTRY_NOT_REGISTRY);
        }
        return new RegistryParseResult(
                summaryLines.isEmpty() ? null : parseSummary(summaryLines),
                hasBody ? parseBody(bodyLines) : null,
                uniqueNo(pages));
    }

    /** 부동산 고유번호. 쪽마다 머리글에 찍히는데, 다른 번호가 섞여 있으면 어느 집 것인지 알 수 없어 null 로 둔다(같은 집 비교를 하지 않는 쪽이 안전). */
    static String uniqueNo(List<List<PdfLine>> pages) {
        String found = null;
        for (List<PdfLine> page : pages) {
            for (PdfLine line : page) {
                Matcher m = UNIQUE_NO.matcher(compact(line.raw()));
                while (m.find()) {
                    String no = m.group(1) + m.group(2) + m.group(3);
                    if (found != null && !found.equals(no)) {
                        return null;
                    }
                    found = no;
                }
            }
        }
        return found;
    }

    /**
     * 칸 안 글자가 세로 가운데 정렬이라, 권리자 칸이 여러 줄이면 그 첫 줄이 순위번호 줄보다 위에 찍힌다. 위치순으로 뽑으면 그 줄이 순위번호 앞에 나와 직전 항목에
     * 붙어 버린다(예: "수탁자 …" 줄이 "3 소유권이전" 앞에). 표의 가로 경계선으로 행을 나눠, 같은 행에 있는 줄은 순위번호 줄 뒤로 옮긴다.
     */
    private static List<PdfLine> keepRowsTogether(List<PdfLine> page) {
        List<PdfLine> out = new ArrayList<>(page);
        if (out.stream().mapToInt(PdfLine::row).distinct().count() < 2) {
            return out; // 경계선을 못 찾은 페이지는 손대지 않는다
        }
        for (int i = 0; i + 1 < out.size(); i++) {
            PdfLine b = out.get(i + 1);
            if (!startsEntry(b)) {
                continue;
            }
            int from = i + 1;
            while (from > 0
                    && !startsEntry(out.get(from - 1))
                    && !isBarrier(out.get(from - 1))
                    && out.get(from - 1).row() == b.row()) {
                from--;
            }
            if (from < i + 1) {
                out.remove(i + 1);
                out.add(from, b);
            }
        }
        return out;
    }

    /** 구 제목·요약 페이지 소제목·표 머리글·페이지 머리글은 행 묶기에서 넘지 않는다. */
    private static boolean isBarrier(PdfLine line) {
        String c = compact(line.raw());
        return isPageHeader(c)
                || c.contains("【")
                || c.matches("^\\d\\.\\S.*")
                || c.startsWith("[참고사항]")
                || c.contains("이하여백");
    }

    private static boolean startsEntry(PdfLine line) {
        Matcher m = RANK_LINE.matcher(line.raw());
        return m.find() && PURPOSE.matcher(m.group(2).replaceAll("\\s+", "")).matches();
    }

    // ───────────────────────── 본문 ─────────────────────────

    private static RegistrySource parseBody(List<PdfLine> lines) {
        Map<RegistrySection, List<Entry>> entries = new EnumMap<>(RegistrySection.class);
        entries.put(RegistrySection.GAP, new ArrayList<>());
        entries.put(RegistrySection.EUL, new ArrayList<>());

        RegistrySection section = null;
        Entry current = null;
        boolean ended = false;
        for (PdfLine line : lines) {
            String c = compact(line.raw());
            if (c.contains("【갑구】")) {
                section = RegistrySection.GAP;
                current = null;
                continue;
            }
            if (c.contains("【을구】")) {
                section = RegistrySection.EUL;
                current = null;
                continue;
            }
            if (c.contains("【표제부】")) {
                section = null;
                current = null;
                continue;
            }
            if (c.contains("이하여백")) {
                ended = true;
            }
            if (ended || section == null || isPageHeader(c)) {
                continue;
            }
            current = addLine(entries.get(section), section, current, line);
        }

        Map<RegistrySection, Set<String>> canceled = new EnumMap<>(RegistrySection.class);
        Map<RegistrySection, Set<String>> trustCanceled = new EnumMap<>(RegistrySection.class);
        for (RegistrySection s : RegistrySection.values()) {
            canceled.put(s, new LinkedHashSet<>());
            trustCanceled.put(s, new LinkedHashSet<>());
            collectCanceled(entries.get(s), canceled.get(s), trustCanceled.get(s));
        }

        List<Entry> gap = entries.get(RegistrySection.GAP);
        boolean hasTrust =
                gap.stream()
                        .filter(e -> !e.struck())
                        .filter(e -> !canceled.get(RegistrySection.GAP).contains(e.mainRank()))
                        .filter(e -> !trustCanceled.get(RegistrySection.GAP).contains(e.mainRank()))
                        .anyMatch(e -> e.cleanCompact().contains("신탁원부"));

        Integer ownerCount = null;
        List<String> ownerNames = List.of();
        List<String> transferNos = new ArrayList<>();
        for (Entry e : gap) {
            String p = e.purposeFull();
            boolean ownership =
                    p.startsWith("소유권보존") || (p.startsWith("소유권이전") && !p.contains("청구권"));
            if (!e.isSub()
                    && ownership
                    && !e.struck()
                    && !canceled.get(RegistrySection.GAP).contains(e.rank())) {
                int n = count(OWNER_WORD, e.cleanCompact());
                ownerCount = n == 0 ? null : n;
                ownerNames = names(BODY_OWNER_NAME, e.cleanCompact());
                String receiptNo = firstReceiptNo(e.cleanCompact());
                if (receiptNo != null) {
                    transferNos.add(receiptNo);
                }
            }
        }

        OffsetDateTime issuedAt = null;
        boolean hasTime = false;
        boolean pending = false;
        for (PdfLine line : lines) {
            String c = compact(line.raw());
            pending |= c.contains("신청사건처리중");
            Matcher m = VIEWED_AT.matcher(c);
            if (issuedAt == null && m.find()) {
                issuedAt =
                        at(m.group(1), m.group(2), m.group(3), m.group(4), m.group(5), m.group(6));
                hasTime = true;
            }
        }
        if (issuedAt == null) {
            for (PdfLine line : lines) {
                Matcher m = ISSUED_DATE.matcher(compact(line.raw()));
                if (m.find()) {
                    issuedAt = at(m.group(1), m.group(2), m.group(3), "0", "0", "0");
                    break;
                }
            }
        }

        String[] dongHo = dongHo(lines);
        return new RegistrySource(
                RegistrySource.Origin.BODY,
                issuedAt,
                hasTime,
                pending,
                hasTrust,
                ownerCount,
                jibun(lines),
                dongHo[0],
                dongHo[1],
                ownerNames,
                List.copyOf(transferNos),
                mortgages(entries.get(RegistrySection.EUL), canceled.get(RegistrySection.EUL)),
                restrictions(entries, canceled),
                sorted(canceled),
                sorted(trustCanceled),
                subRanks(entries));
    }

    // ───────────────────────── 요약 페이지 ─────────────────────────

    private static RegistrySource parseSummary(List<PdfLine> lines) {
        Map<RegistrySection, List<Entry>> entries = new EnumMap<>(RegistrySection.class);
        entries.put(RegistrySection.GAP, new ArrayList<>());
        entries.put(RegistrySection.EUL, new ArrayList<>());

        int part = 0; // 1 소유지분현황 · 2 소유지분 외 갑구 · 3 을구 · 9 참고사항
        Entry current = null;
        int ownerMarks = 0;
        boolean soleOwner = false;
        boolean trust = false;
        List<String> summaryNames = new ArrayList<>();
        for (PdfLine line : lines) {
            String c = compact(line.raw());
            if (c.startsWith("1.소유지분현황")) {
                part = 1;
                continue;
            }
            if (c.startsWith("2.소유지분을제외한")) {
                part = 2;
                current = null;
                continue;
            }
            if (c.startsWith("3.(근)저당권")) {
                part = 3;
                current = null;
                continue;
            }
            if (c.startsWith("[참고사항]")) {
                part = 9;
                continue;
            }
            if (part == 1) {
                ownerMarks += count(Pattern.compile("\\((소유자|공유자)\\)"), c);
                soleOwner |= c.contains("단독소유");
                summaryNames.addAll(names(SUMMARY_OWNER_NAME, c));
            }
            if (part == 1 || part == 2) {
                trust |= compact(line.clean()).contains("신탁");
            }
            if (part == 2) {
                current =
                        addLine(
                                entries.get(RegistrySection.GAP),
                                RegistrySection.GAP,
                                current,
                                line);
            } else if (part == 3) {
                current =
                        addLine(
                                entries.get(RegistrySection.EUL),
                                RegistrySection.EUL,
                                current,
                                line);
            }
        }

        OffsetDateTime issuedAt = null;
        for (PdfLine line : lines) {
            Matcher m = PRINTED_AT.matcher(compact(line.raw()));
            if (m.find()) {
                int hour = Integer.parseInt(m.group(5)) % 12 + ("오후".equals(m.group(4)) ? 12 : 0);
                issuedAt =
                        at(
                                m.group(1),
                                m.group(2),
                                m.group(3),
                                String.valueOf(hour),
                                m.group(6),
                                m.group(7));
                break;
            }
        }

        Map<RegistrySection, Set<String>> none = new EnumMap<>(RegistrySection.class);
        none.put(RegistrySection.GAP, Set.of());
        none.put(RegistrySection.EUL, Set.of());
        String[] dongHo = dongHo(lines);
        Integer owners = ownerMarks > 0 ? Integer.valueOf(ownerMarks) : soleOwner ? 1 : null;
        return new RegistrySource(
                RegistrySource.Origin.SUMMARY,
                issuedAt,
                issuedAt != null,
                null, // 요약 페이지에는 신청사건 처리중 표시가 없다
                trust,
                owners,
                jibun(lines),
                dongHo[0],
                dongHo[1],
                List.copyOf(summaryNames),
                null, // 요약 페이지에는 소유권 등기 접수번호가 없다
                mortgages(entries.get(RegistrySection.EUL), Set.of()),
                restrictions(entries, none),
                null, // 요약 페이지는 말소 항목을 이미 빼고 보여 주므로 말소 순위를 알 수 없다
                null,
                subRanks(entries));
    }

    // ───────────────────────── 공통 ─────────────────────────

    /** 순위번호로 시작하는 줄이면 새 항목, 아니면 직전 항목에 붙인다. */
    private static Entry addLine(
            List<Entry> list, RegistrySection section, Entry current, PdfLine line) {
        Matcher m = RANK_LINE.matcher(line.raw());
        if (m.find()) {
            String purpose = m.group(2).replaceAll("\\s+", "");
            if (PURPOSE.matcher(purpose).matches()) {
                Entry entry = new Entry(section, m.group(1), purpose, m.start(1), m.end(2));
                entry.lines.add(line);
                list.add(entry);
                return entry;
            }
        }
        if (current != null) {
            current.lines.add(line);
        }
        return current;
    }

    private static void collectCanceled(
            List<Entry> entries, Set<String> canceled, Set<String> trustCanceled) {
        for (Entry e : entries) {
            if (e.struck()) {
                canceled.add(e.rank());
                continue;
            }
            // "1번근저당권설정등기말소"처럼 항목 자체가 말소 등기인 경우
            Matcher self = CANCEL_REF.matcher(e.purposeFull());
            if (self.find()) {
                (self.group(2).contains("신탁") ? trustCanceled : canceled).add(self.group(1));
            }
            // "2번신탁등기말소"처럼 다른 항목 안의 줄로 들어간 경우
            for (int i = 1; i < e.lines.size(); i++) {
                Matcher inner = CANCEL_REF.matcher(compact(e.lines.get(i).clean()));
                if (inner.find()) {
                    (inner.group(2).contains("신탁") ? trustCanceled : canceled).add(inner.group(1));
                }
            }
        }
    }

    private static List<MortgageItem> mortgages(List<Entry> eul, Set<String> canceled) {
        Map<String, MortgageItem> byRank = new LinkedHashMap<>();
        for (Entry e : eul) {
            if (e.isSub() || e.struck() || canceled.contains(e.rank())) {
                continue;
            }
            if (e.purposeFull().startsWith("근저당권설정")) {
                String c = e.cleanCompact();
                byRank.put(
                        e.rank(),
                        new MortgageItem(e.rank(), firstDate(c), firstReceiptNo(c), maxClaim(c)));
            }
        }
        // 16-1 근저당권변경 → 16 의 채권최고액을 변경 금액으로
        for (Entry e : eul) {
            if (!e.isSub() || e.struck() || !e.purposeFull().contains("근저당권변경")) {
                continue;
            }
            MortgageItem base = byRank.get(e.mainRank());
            Long changed = maxClaim(e.cleanCompact());
            if (base != null && changed != null) {
                byRank.put(
                        base.rankNo(),
                        new MortgageItem(
                                base.rankNo(), base.receiptDate(), base.receiptNo(), changed));
            }
        }
        return List.copyOf(byRank.values());
    }

    private static List<RestrictionItem> restrictions(
            Map<RegistrySection, List<Entry>> entries, Map<RegistrySection, Set<String>> canceled) {
        List<RestrictionItem> out = new ArrayList<>();
        for (RegistrySection s : RegistrySection.values()) {
            for (Entry e : entries.get(s)) {
                if (e.isSub() || e.struck() || canceled.get(s).contains(e.rank())) {
                    continue;
                }
                RestrictionType type = restrictionType(e.purposeFull());
                if (type != null) {
                    String c = e.cleanCompact();
                    out.add(
                            new RestrictionItem(
                                    type, s, e.rank(), firstDate(c), firstReceiptNo(c)));
                }
            }
        }
        return out;
    }

    private static RestrictionType restrictionType(String purpose) {
        if (purpose.contains("말소")) {
            return null;
        }
        if (purpose.startsWith("가압류")) {
            return RestrictionType.PROVISIONAL_SEIZURE;
        }
        if (purpose.startsWith("압류")) {
            return RestrictionType.SEIZURE;
        }
        if (purpose.contains("경매개시결정")) {
            return RestrictionType.AUCTION;
        }
        if (purpose.startsWith("주택임차권") || purpose.startsWith("임차권")) {
            return RestrictionType.LEASEHOLD_REGISTRATION;
        }
        return null;
    }

    private static Map<RegistrySection, List<String>> subRanks(
            Map<RegistrySection, List<Entry>> entries) {
        Map<RegistrySection, List<String>> out = new EnumMap<>(RegistrySection.class);
        for (RegistrySection s : RegistrySection.values()) {
            out.put(
                    s,
                    entries.get(s).stream()
                            .filter(Entry::isSub)
                            .filter(e -> !e.struck())
                            .map(Entry::rank)
                            .toList());
        }
        return out;
    }

    private static Map<RegistrySection, List<String>> sorted(
            Map<RegistrySection, Set<String>> ranks) {
        Map<RegistrySection, List<String>> out = new EnumMap<>(RegistrySection.class);
        Comparator<String> byNumber =
                Comparator.comparingInt((String r) -> Integer.parseInt(r.split("-")[0]))
                        .thenComparing(r -> r);
        ranks.forEach((s, set) -> out.put(s, set.stream().sorted(byNumber).toList()));
        return out;
    }

    /**
     * 상단 "[집합건물] 서울특별시 은평구 구산동 26-21 …"에서 법정동 + 본번지("구산동 26-21"). 주소 검색 결과의 지번 주소와 같은 규칙({@link
     * #jibunKey})으로 뽑아 비교한다. "외 2필지"처럼 여러 필지면 첫 필지만.
     */
    private static String jibun(List<PdfLine> lines) {
        for (PdfLine line : lines) {
            String raw = line.raw().trim();
            if (raw.startsWith("[집합건물]") || raw.startsWith("[건물]") || raw.startsWith("[토지]")) {
                return jibunKey(raw);
            }
        }
        return null;
    }

    /** "… 구산동 26-21 …" → "구산동 26-21". 법정동(동·리·가) 바로 뒤의 번지만 본다(도로명 "…로 17"은 무시). 못 찾으면 null. */
    public static String jibunKey(String address) {
        if (address == null) {
            return null;
        }
        Matcher m = JIBUN.matcher(address);
        return m.find() ? m.group(1) + " " + m.group(2) : null;
    }

    private static List<String> names(Pattern p, String compact) {
        List<String> out = new ArrayList<>();
        Matcher m = p.matcher(compact);
        while (m.find()) {
            out.add(m.group(1));
        }
        return List.copyOf(out);
    }

    /** 상단 "[집합건물] … 제101동 제5층 제502호"에서 동·호. 토지·단독 건물이면 둘 다 null. */
    private static String[] dongHo(List<PdfLine> lines) {
        for (PdfLine line : lines) {
            String raw = line.raw().trim();
            if (!raw.startsWith("[집합건물]")) {
                continue;
            }
            Matcher d = DONG.matcher(raw);
            Matcher h = HO.matcher(raw);
            return new String[] {d.find() ? d.group(1) : null, h.find() ? h.group(1) : null};
        }
        return new String[] {null, null};
    }

    private static boolean isSectionMarker(String compact) {
        return compact.contains("【갑구】") || compact.contains("【을구】");
    }

    private static boolean isPageHeader(String c) {
        return c.startsWith("[집합건물]")
                || c.startsWith("[건물]")
                || c.startsWith("[토지]")
                || c.startsWith("[인터넷발급]")
                || c.startsWith("열람일시")
                || c.startsWith("열람용")
                || c.startsWith("순위번호")
                || c.startsWith("발행번호")
                || c.startsWith("고유번호")
                || c.matches("^\\d+/\\d+$");
    }

    private static LocalDate firstDate(String compact) {
        Matcher m = DATE.matcher(compact);
        return m.find()
                ? LocalDate.of(
                        Integer.parseInt(m.group(1)),
                        Integer.parseInt(m.group(2)),
                        Integer.parseInt(m.group(3)))
                : null;
    }

    private static String firstReceiptNo(String compact) {
        Matcher m = RECEIPT_NO.matcher(compact);
        return m.find() ? m.group(1) : null;
    }

    private static Long maxClaim(String compact) {
        Matcher m = MAX_CLAIM.matcher(compact);
        return m.find() ? Long.parseLong(m.group(1).replace(",", "")) : null;
    }

    private static OffsetDateTime at(String y, String mo, String d, String h, String mi, String s) {
        return OffsetDateTime.of(
                LocalDateTime.of(
                        Integer.parseInt(y),
                        Integer.parseInt(mo),
                        Integer.parseInt(d),
                        Integer.parseInt(h),
                        Integer.parseInt(mi),
                        Integer.parseInt(s)),
                SEOUL);
    }

    private static int count(Pattern p, String s) {
        Matcher m = p.matcher(s);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    static String compact(String s) {
        return s.replaceAll("\\s+", "");
    }

    /** 순위번호 하나로 시작해 다음 순위번호 전까지 이어지는 줄 묶음. */
    private static final class Entry {
        final RegistrySection section;
        final String rank;
        final String purpose;
        final int headFrom;
        final int headTo;
        final List<PdfLine> lines = new ArrayList<>();

        Entry(RegistrySection section, String rank, String purpose, int headFrom, int headTo) {
            this.section = section;
            this.rank = rank;
            this.purpose = purpose;
            this.headFrom = headFrom;
            this.headTo = headTo;
        }

        String rank() {
            return rank;
        }

        boolean isSub() {
            return rank.contains("-");
        }

        String mainRank() {
            return rank.split("-")[0];
        }

        /** 순위번호·등기목적 글자가 절반 넘게 취소선이면 말소된 항목. */
        boolean struck() {
            return lines.get(0).struckRatio(headFrom, headTo) > 0.5;
        }

        /** "1번근저당권설정등" + 다음 줄 "기말소"처럼 칸 안에서 줄이 바뀐 등기목적을 이어 붙인다. */
        String purposeFull() {
            if (lines.size() > 1) {
                String next = lines.get(1).clean().trim();
                Matcher m = Pattern.compile("^([가-힣]+)(?=\\s|$)").matcher(next);
                if (m.find() && !PURPOSE_COMPLETE.matcher(purpose).find()) {
                    return purpose + m.group(1);
                }
            }
            return purpose;
        }

        String cleanCompact() {
            StringBuilder sb = new StringBuilder();
            for (PdfLine l : lines) {
                sb.append(compact(l.clean()));
            }
            return sb.toString();
        }

        private static final Pattern PURPOSE_COMPLETE =
                Pattern.compile("(설정|보존|이전|압류|가압류|가처분|결정|말소|변경|경정|공고|임차권|신탁|부기)$");
    }
}
