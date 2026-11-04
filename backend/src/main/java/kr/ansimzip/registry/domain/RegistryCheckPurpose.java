package kr.ansimzip.registry.domain;

/** API.md 3장 {@code registryCheckPurpose}. 계약 전 · 잔금 송금 전 · 전입신고 다음 날 (3회). */
public enum RegistryCheckPurpose {
    BEFORE_CONTRACT,
    BEFORE_BALANCE,
    AFTER_MOVE_IN
}
