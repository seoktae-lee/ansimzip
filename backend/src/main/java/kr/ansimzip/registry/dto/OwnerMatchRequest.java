package kr.ansimzip.registry.dto;

/** 계약 중 1번 집주인 본인 확인: 신분증에서 본 이름 (API.md 8-7 owner-match). 대조 뒤 버린다. */
public record OwnerMatchRequest(String name) {

    /** 로그에 실명이 찍히지 않게 */
    @Override
    public String toString() {
        return "OwnerMatchRequest[name=***]";
    }
}
