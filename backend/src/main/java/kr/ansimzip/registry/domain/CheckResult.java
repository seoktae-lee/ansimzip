package kr.ansimzip.registry.domain;

/** API.md 4-1 카드 결과. 위험이라고 단정하지 않는다. VIOLATION 은 ③ 특약 위반 소지 전용(코랄). */
public enum CheckResult {
    NO_ISSUE,
    NEEDS_CHECK,
    VIOLATION
}
