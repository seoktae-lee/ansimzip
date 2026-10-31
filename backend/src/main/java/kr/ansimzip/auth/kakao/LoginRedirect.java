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
        String lower = value.toLowerCase(Locale.ROOT);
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
