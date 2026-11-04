package kr.ansimzip.price.domain;

/** API.md 8-9. {@code AMBIGUOUS} 는 오피스텔 후보가 여러 개라 사용자가 골라야 할 때. */
public enum OfficialPriceStatus {
    FOUND,
    NOT_FOUND,
    UNAVAILABLE,
    AMBIGUOUS
}
