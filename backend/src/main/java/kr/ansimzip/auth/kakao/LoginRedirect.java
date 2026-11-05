package kr.ansimzip.auth.kakao;

import java.net.URI;
import java.util.Locale;

/** Host/Forwarded 헤더나 사용자 입력으로 외부 복귀 주소를 만들지 않는다. */
public final class LoginRedirect {
    private LoginRedirect() {}

    public static String safe(String value) {
        if (value == null
                || value.length() > 2000
                || !value.startsWith("/")
                || value.startsWith("//")) return "/timeline";
        // 인코딩 우회는 경로에서만 막는다. 쿼리 값의 "/" 는 URLSearchParams 가 %2F 로 만드는 정상 값이다.
        int end = value.length();
        for (char mark : new char[] {'?', '#'}) {
            int at = value.indexOf(mark);
            if (at >= 0 && at < end) end = at;
        }
        String lower = value.substring(0, end).toLowerCase(Locale.ROOT);
        if (value.contains("\\")
                || value.chars().anyMatch(c -> c <= 32 || c == 127)
                || lower.contains("%2f")
                || lower.contains("%5c")
                || lower.contains("%25")
                || lower.contains("%0d")
                || lower.contains("%0a")) return "/timeline";
        try {
            URI uri = URI.create(value);
            if (uri.isAbsolute()
                    || uri.getRawAuthority() != null
                    || uri.getPath().startsWith("/api/")) return "/timeline";
            return value;
        } catch (IllegalArgumentException e) {
            return "/timeline";
        }
    }
}
