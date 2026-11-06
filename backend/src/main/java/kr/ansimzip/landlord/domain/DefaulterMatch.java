package kr.ansimzip.landlord.domain;

/** 명단 조회 결과 (API.md 4-1). UNAVAILABLE 을 "명단에 없음"으로 보여주면 안 된다. */
public enum DefaulterMatch {
    MATCHED,
    NOT_MATCHED,
    UNAVAILABLE
}
