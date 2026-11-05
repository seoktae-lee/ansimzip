package kr.ansimzip.registry.domain;

import java.time.OffsetDateTime;
import java.util.List;
import kr.ansimzip.registry.parser.MortgageItem;
import kr.ansimzip.registry.parser.RestrictionItem;

/**
 * 등기부 한 장에서 판단에 필요한 값만 남긴 것 (API.md 6장 {@code registry_check}). 실명 · 주소 · 근저당권자는 없다.
 *
 * <p>저장하지 않는 계약 전 결과도, 저장한 결과를 다시 읽을 때도 이 모양에서 카드를 만든다. 그래서 두 흐름의 결과가 어긋나지 않는다.
 *
 * @param ownerNameHashes 소유자 이름 HMAC. 저장하지 않는 흐름에서는 빈 목록
 * @param ownerTransferReceiptNos 본문이 없으면 null(알 수 없음)
 * @param mortgages 요약 · 본문 합집합(8-7)
 */
public record RegistrySnapshot(
        RegistryCheckPurpose purpose,
        OffsetDateTime issuedAt,
        boolean pendingApplication,
        boolean hasTrust,
        List<String> ownerNameHashes,
        OwnerNameMatch ownerNameMatch,
        List<String> ownerTransferReceiptNos,
        boolean addressMatched,
        boolean mortgageSourceMismatch,
        boolean restrictionSourceMismatch,
        List<MortgageItem> mortgages,
        List<RestrictionItem> restrictions) {}
