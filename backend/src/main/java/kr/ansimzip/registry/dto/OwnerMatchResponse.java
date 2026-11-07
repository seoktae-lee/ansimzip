package kr.ansimzip.registry.dto;

import java.time.OffsetDateTime;
import kr.ansimzip.registry.domain.OwnerNameMatch;

/**
 * API.md 8-7 owner-match 응답. 어느 등기부와 비교했는지 화면이 보여 줄 수 있게 결과 ID · 열람 일시를 같이 준다. {@code NO_REGISTRY}
 * 면 둘 다 null.
 */
public record OwnerMatchResponse(
        OwnerNameMatch ownerNameMatch, Long registryCheckId, OffsetDateTime issuedAt) {}
