package kr.ansimzip.common.privacy;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LLM 으로 가는 모든 글은 이 클래스를 거친다 (API.md 2-5). 카톡 대화에는 집주인·중개사 전화번호, 계좌번호가 그대로 섞여 들어온다.
 *
 * <p>순서가 중요하다. 주민번호(13자리)를 먼저 가려야 전화번호·계좌 패턴이 그 일부를 잘못 잡지 않는다.
 */
public final class Masker {

    private Masker() {}

    private static final Pattern RRN = Pattern.compile("(?<!\\d)\\d{6}\\s?-\\s?[1-8]\\d{6}(?!\\d)");
    private static final Pattern EMAIL =
            Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}");
    private static final Pattern PARTICIPANT =
            Pattern.compile("(?m)^(\\h*)\\[(?!\\s*(?:\\d|(?:AM|PM|오전|오후)\\s*\\d))[^\\]\\r\\n]+\\]");
    // 휴대폰 "대화 내보내기" 줄: 연도가 시각보다 앞에 있고 "시각, 이름 : 내용" 꼴이다.
    // 안드로이드 "2026년 11월 1일 오후 2:00, 홍길동 : …", iPhone "2026. 11. 1. 오후 2:00, 홍길동 : …",
    // 영어 "Nov 1, 2026 at 2:00 PM, John Kim : …". 연도를 요구해서 "오후 2:00, 잔금 : 3억" 같은 보통 메시지는 남긴다.
    private static final Pattern EXPORT_LINE =
            Pattern.compile(
                    "(?m)^(\\h*[^\\r\\n]{0,25}?\\d{4}[^\\r\\n]{0,20}?\\d{1,2}:\\d{2}(?::\\d{2})?"
                            + "(?:\\h*(?:AM|PM|am|pm))?\\h*,\\h*)[^:\\r\\n]{1,40}?(\\h+:\\h)");
    // PC 카톡 CSV 내보내기 "2026-11-01 14:00:00,\"홍길동\",\"내용\""
    private static final Pattern EXPORT_CSV =
            Pattern.compile(
                    "(?m)^(\\h*\\d{4}-\\d{2}-\\d{2}\\h+\\d{1,2}:\\d{2}(?::\\d{2})?,)(\"?)[^\",\\r\\n]{1,40}\\2(?=,)");
    private static final Pattern INTERNATIONAL_PHONE =
            Pattern.compile("(?<!\\d)\\+82[-. ]?0?1[016789][-. ]?\\d{3,4}[-. ]?\\d{4}(?!\\d)");
    // 휴대폰 010-1234-5678 / 01012345678, 유선 02-123-4567, 031-1234-5678, 대표번호 1588-1234
    private static final Pattern PHONE =
            Pattern.compile(
                    "(?<!\\d)(?:01[016789]|0[2-6][0-9]?|070|050\\d)[-.\\s]?\\d{3,4}[-.\\s]?\\d{4}(?!\\d)"
                            + "|(?<!\\d)1[568][0-9]{2}-\\d{4}(?!\\d)");
    // 계좌 후보: 하이픈으로 끊긴 숫자 덩어리 또는 이어진 숫자. 실제로 가릴지는 숫자 개수(10~16)로 정한다 —
    // "2026-11-28" 같은 날짜까지 가리면 일정 추출이 망가진다
    private static final Pattern ACCOUNT_CANDIDATE =
            Pattern.compile("(?<![\\d-])\\d+(?:-\\d+)*(?![\\d-])");
    // "김철수님", "철수 씨". 2~4글자 한글 + 님/씨
    private static final Pattern HONORIFIC_NAME = Pattern.compile("([가-힣]{2,4})(\\s?)(님|씨)");

    /** 역할·직함은 이름이 아니므로 남긴다. "사장님이 잔금일을 바꾸재요"에서 "사장님"을 가리면 누가 한 말인지 LLM 이 알 수 없어 일정 추출이 틀어진다. */
    private static final Set<String> ROLE_WORDS =
            Set.of(
                    "사장", "집주인", "주인", "임대인", "임차인", "세입자", "중개사", "공인중개사", "부동산", "실장", "대표", "소장",
                    "팀장", "과장", "부장", "차장", "대리", "주임", "이사", "고객", "선생", "기사", "사모", "회원", "여러분",
                    "관리인", "건물주", "매니저", "담당자", "상담사", "법무사", "변호사", "어머", "아버", "어머니", "아버지", "할머",
                    "할아버", "형님", "누님", "언니", "오빠", "누나", "아저", "아주머");

    public static String mask(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        String masked = PARTICIPANT.matcher(text).replaceAll("$1[참여자]");
        masked = EXPORT_LINE.matcher(masked).replaceAll("$1[참여자]$2");
        masked = EXPORT_CSV.matcher(masked).replaceAll("$1$2[참여자]$2");
        masked = INTERNATIONAL_PHONE.matcher(masked).replaceAll("[전화]");
        masked = RRN.matcher(masked).replaceAll("[주민번호]");
        masked = EMAIL.matcher(masked).replaceAll("[이메일]");
        masked = PHONE.matcher(masked).replaceAll("[전화]");
        masked = maskAccounts(masked);
        return maskNames(masked);
    }

    private static String maskAccounts(String text) {
        Matcher m = ACCOUNT_CANDIDATE.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            long digits = m.group().chars().filter(Character::isDigit).count();
            m.appendReplacement(
                    sb,
                    Matcher.quoteReplacement(digits >= 10 && digits <= 16 ? "[계좌]" : m.group()));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String maskNames(String text) {
        Matcher m = HONORIFIC_NAME.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String word = m.group(1);
            String replacement = isRoleWord(word) ? m.group() : "[이름]" + m.group(2) + m.group(3);
            m.appendReplacement(sb, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    /** "중개사", "공인중개사", "부동산사장" 처럼 역할어로 끝나면 이름이 아니다 */
    private static boolean isRoleWord(String word) {
        return ROLE_WORDS.stream().anyMatch(word::endsWith);
    }
}
