package kr.ansimzip.contract.dto;

import java.time.OffsetDateTime;

/** API.md 8-3 본문. 계약 행이 없으면 모든 값이 null이고 currentPhase만 BEFORE. */
public record ContractResponse(
        String houseType,
        String leaseType,
        Long deposit,
        Long monthlyRent,
        Address address,
        String contractDate,
        String downPaymentDate,
        String interimPaymentDate,
        String balanceDate,
        String moveInDate,
        String moveInReportDate,
        String brokerFeeDate,
        String leaseEndDate,
        String currentPhase,
        OffsetDateTime updatedAt) {
    public record Address(
            String roadAddress,
            String jibunAddress,
            String dong,
            String ho,
            String admCd,
            String pnu) {}
}
