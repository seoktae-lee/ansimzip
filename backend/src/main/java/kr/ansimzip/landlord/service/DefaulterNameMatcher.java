package kr.ansimzip.landlord.service;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 입력 이름과 CUST_NM 비교 (API.md 8-8). 전체 이름, 법인명, 괄호 안 대표자 중 하나와 같으면 일치로 본다.
 *
 * <p>법인 표기: {@code (주)회사 (대표)} · {@code 회사(주) (대표)} · {@code (유)회사 (대표)} · {@code 회사 (대표)} · {@code
 * (주)회사 (대표, 대표)} · {@code (주)회사} · {@code 회사(-)}
 */
final class DefaulterNameMatcher {

    private static final Pattern PARENTHESES = Pattern.compile("\\(([^()]*)\\)");
    private static final Pattern WHITESPACE = Pattern.compile("[\\s\\p{Z}]+");

    /** 회사 형태 표시. 이름이 아니다 */
    private static final Set<String> NOT_NAMES = Set.of("주", "유", "-");

    private DefaulterNameMatcher() {}

    static boolean matches(String input, String customerName) {
        Set<String> inputs = new HashSet<>();
        inputs.add(compact(input));
        // "(주)회사" 로 입력해도 법인명 "회사" 와 비교되게 한다
        inputs.add(companyName(compact(input)));
        inputs.remove("");
        return inputs.stream().anyMatch(candidates(customerName)::contains);
    }

    private static Set<String> candidates(String customerName) {
        String name = compact(customerName);
        Set<String> candidates = new HashSet<>();
        candidates.add(name);
        candidates.add(companyName(name));

        Matcher parentheses = PARENTHESES.matcher(name);
        while (parentheses.find()) {
            for (String token : parentheses.group(1).split(",")) {
                if (!NOT_NAMES.contains(token)) {
                    candidates.add(token);
                }
            }
        }
        candidates.remove("");
        return candidates;
    }

    private static String companyName(String compactName) {
        return PARENTHESES.matcher(compactName).replaceAll("");
    }

    private static String compact(String value) {
        return WHITESPACE.matcher(Normalizer.normalize(value, Normalizer.Form.NFC)).replaceAll("");
    }
}
