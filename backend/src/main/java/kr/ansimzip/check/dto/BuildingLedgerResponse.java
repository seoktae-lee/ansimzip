package kr.ansimzip.check.dto;

import java.math.BigDecimal;
import java.time.*;

public record BuildingLedgerResponse(
        String buildingName,
        String mainPurpose,
        String detailPurpose,
        LocalDate approvalDate,
        Unit unit,
        boolean isUnitFound,
        Match unitMatchStatus,
        OffsetDateTime checkedAt) {
    public enum Match {
        MATCHED,
        NOT_FOUND,
        AMBIGUOUS,
        NOT_REQUESTED,
        INCOMPLETE
    }

    public record Unit(String dong, String ho, BigDecimal exclusiveArea, String purpose) {}
}
