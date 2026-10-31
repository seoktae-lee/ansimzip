package kr.ansimzip.auth.domain;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Locale;

/** 화면 언어. JSON·DB 모두 소문자 코드({@code "ko"})로 주고받는다 (API.md 3장). */
public enum Language {
    KO,
    EN,
    ZH,
    VI,
    JA;

    @JsonValue
    public String code() {
        return name().toLowerCase(Locale.ROOT);
    }

    @JsonCreator
    public static Language fromCode(String code) {
        return Arrays.stream(values())
                .filter(l -> l.code().equals(code))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("지원하지 않는 언어: " + code));
    }
}
