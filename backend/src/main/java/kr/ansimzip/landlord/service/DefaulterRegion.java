package kr.ansimzip.landlord.service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * ADDR 에서 시·도 + 시·군·구 + 읍·면·동까지만 남긴다 (API.md 8-8). 도로명·번지·건물·호수는 보내지 않는다.
 *
 * <p>읍·면·동은 괄호 안 첫 항목, 없으면 시·군·구 바로 다음 단어에서만 찾는다. 그 뒤의 단어까지 보면 {@code 나동} 같은 건물 동을 법정동으로 잘못 보낸다.
 */
final class DefaulterRegion {

    private static final Pattern CITY = Pattern.compile("[가-힣]+시");
    private static final Pattern DISTRICT = Pattern.compile("[가-힣]+[시군구]");
    private static final Pattern WARD = Pattern.compile("[가-힣]+구");

    /** {@code 불광동} · {@code 역삼1동} · {@code 봉담읍} · {@code 을지로3가}. 숫자로 시작하는 {@code 10동} 은 제외 */
    private static final Pattern NEIGHBORHOOD = Pattern.compile("[가-힣]+\\d*[읍면동]|[가-힣]+\\d+가");

    private DefaulterRegion() {}

    /** 주소가 비면 {@code null}. */
    static String of(String address) {
        if (address == null || address.isBlank()) {
            return null;
        }
        String trimmed = address.strip();
        int open = trimmed.indexOf('(');
        String head = open < 0 ? trimmed : trimmed.substring(0, open);
        String[] words = head.strip().split("\\s+");

        List<String> region = new ArrayList<>();
        region.add(words[0]);
        int next = 1;
        if (next < words.length && DISTRICT.matcher(words[next]).matches()) {
            region.add(words[next]);
            next++;
            // 고양시 일산동구처럼 시 아래 구가 있는 주소
            if (next < words.length
                    && CITY.matcher(words[next - 1]).matches()
                    && WARD.matcher(words[next]).matches()) {
                region.add(words[next]);
                next++;
            }
        }

        String neighborhood = inParentheses(trimmed, open);
        if (neighborhood == null && next < words.length) {
            String word = words[next].replaceAll(",+$", "");
            neighborhood = NEIGHBORHOOD.matcher(word).matches() ? word : null;
        }
        if (neighborhood != null) {
            region.add(neighborhood);
        }
        return String.join(" ", region);
    }

    private static String inParentheses(String address, int open) {
        if (open < 0) {
            return null;
        }
        int close = address.indexOf(')', open);
        String inside =
                close < 0 ? address.substring(open + 1) : address.substring(open + 1, close);
        String first = inside.split(",", 2)[0].strip();
        return NEIGHBORHOOD.matcher(first).matches() ? first : null;
    }
}
