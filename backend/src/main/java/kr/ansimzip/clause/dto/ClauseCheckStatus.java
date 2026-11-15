package kr.ansimzip.clause.dto;

/** 모두 사용자 재확인이 필요한 AI 후보다. MISSING·UNCLEAR 는 위험·위반 판정이 아니다. */
public enum ClauseCheckStatus {
    INCLUDED,
    MISSING,
    UNCLEAR
}
