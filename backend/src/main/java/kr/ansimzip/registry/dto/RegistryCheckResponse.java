package kr.ansimzip.registry.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import kr.ansimzip.registry.domain.CheckResult;
import kr.ansimzip.registry.domain.OwnerNameMatch;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import kr.ansimzip.registry.parser.RegistrySection;
import kr.ansimzip.registry.parser.RestrictionType;

/**
 * 등기부 확인 결과 (API.md 8-7 {@code GET /registry-checks/{id}}, 비로그인은 job {@code result}). 이름 · 주소 · 권리자
 * 이름은 담지 않는다.
 *
 * @param id 저장하지 않은 결과면 null
 */
public record RegistryCheckResponse(
        Long id,
        RegistryCheckPurpose purpose,
        OffsetDateTime issuedAt,
        boolean isStale,
        boolean pendingApplication,
        Base base,
        Summary summary,
        Address address,
        Ownership ownership,
        Mortgage mortgage,
        Restriction restriction,
        OffsetDateTime createdAt) {

    public record Base(long id, RegistryCheckPurpose purpose, OffsetDateTime issuedAt) {}

    public record Summary(int needsCheckCount, int violationCount) {}

    public record Address(CheckResult result, boolean isMatched) {}

    public record Ownership(
            CheckResult result,
            OwnerNameMatch ownerNameMatch,
            boolean hasTrust,
            Boolean isOwnerChanged) {}

    /**
     * @param isSourceMismatch 요약 페이지와 본문 목록이 달라 합집합을 보여 줌 → "원본을 직접 확인하세요"
     */
    public record Mortgage(
            CheckResult result,
            int count,
            long maxClaimTotal,
            int newCount,
            boolean isSourceMismatch,
            List<MortgageItem> items) {}

    public record MortgageItem(
            String rankNo,
            LocalDate receiptDate,
            String receiptNo,
            Long maxClaimAmount,
            boolean isNew) {}

    public record Restriction(
            CheckResult result,
            int newCount,
            boolean isSourceMismatch,
            List<RestrictionItem> items) {}

    public record RestrictionItem(
            RestrictionType type,
            RegistrySection section,
            String rankNo,
            LocalDate receiptDate,
            String receiptNo,
            boolean isNew) {}
}
