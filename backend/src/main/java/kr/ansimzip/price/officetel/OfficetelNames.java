package kr.ansimzip.price.officetel;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 오피스텔 기준시가 파일과 사용자 입력을 같은 모양으로 맞춘다 (API.md 8-9). 적재와 조회가 반드시 이 코드를 같이 쓴다. 한쪽만 바꾸면 이미 적재한 값과 어긋나므로,
 * 규칙을 바꾸면 다시 적재한다.
 */
public final class OfficetelNames {

    private static final Pattern FLOOR_HO = Pattern.compile("^(?:지하)?B?\\d+층(.+)$");
    private static final Pattern DIGITS = Pattern.compile("\\d+");

    private OfficetelNames() {}

    /** 공백 제거, 대문자, 앞의 "제"와 끝의 "호" 제거, "12층101호" → "101", 숫자만 있으면 앞의 0 제거 */
    public static String ho(String raw) {
        String s = compact(raw);
        if (s.startsWith("제")) s = s.substring(1);
        if (s.endsWith("호")) s = s.substring(0, s.length() - 1);
        Matcher floorHo = FLOOR_HO.matcher(s);
        if (floorHo.matches()) s = floorHo.group(1);
        return stripZeros(s);
    }

    /** 공백 제거, 대문자, "1(단일)"과 "-"는 빈 값, 앞의 "주건축물제" · "제"와 끝의 "동" 제거 */
    public static String dong(String raw) {
        String s = compact(raw);
        if (s.equals("1(단일)") || s.equals("-")) return "";
        if (s.startsWith("주건축물제")) s = s.substring("주건축물제".length());
        else if (s.startsWith("제")) s = s.substring(1);
        if (s.endsWith("동")) s = s.substring(0, s.length() - 1);
        return stripZeros(s);
    }

    /** 건물명 비교용. 공백만 빼고 대문자로 (주소 검색 건물명과 파일 건물명은 띄어쓰기가 자주 다르다) */
    public static String name(String raw) {
        return compact(raw);
    }

    /**
     * 파일의 법정동코드 + 특수지코드 + 번지 + 호로 19자리 pnu. 일반지번 1, 산 2. 가,확정예정지번이거나 번지에 글자가 있으면 null (지번으로 찾지
     * 않는다).
     */
    public static String pnu(String admCd, String landType, String lotMain, String lotSub) {
        if (admCd == null || !admCd.matches("\\d{10}")) return null;
        String type =
                switch (landType == null ? "" : landType.trim()) {
                    case "일반지번" -> "1";
                    case "산" -> "2";
                    default -> null;
                };
        if (type == null) return null;
        String main = lot(lotMain);
        String sub = lot(lotSub);
        if (main == null || sub == null) return null;
        return admCd + type + main + sub;
    }

    private static String lot(String raw) {
        String s = raw == null ? "" : raw.trim();
        if (s.isEmpty()) s = "0";
        if (!DIGITS.matcher(s).matches() || s.length() > 4) return null;
        return "0".repeat(4 - s.length()) + s;
    }

    private static String compact(String raw) {
        return raw == null ? "" : raw.replaceAll("\\s+", "").toUpperCase(Locale.ROOT);
    }

    private static String stripZeros(String s) {
        if (!DIGITS.matcher(s).matches()) return s;
        String stripped = s.replaceFirst("^0+", "");
        return stripped.isEmpty() ? "0" : stripped;
    }
}
