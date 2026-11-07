package kr.ansimzip.check.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;

/** 국세청의 사업자 상태다. 중개사 등록이나 거래의 안전을 보증하지 않는다. */
public record BusinessStatusResponse(
        String businessNumber, Status status, LocalDate closedDate, OffsetDateTime checkedAt) {
    public enum Status {
        ACTIVE,
        SUSPENDED,
        CLOSED,
        NOT_REGISTERED
    }
}
