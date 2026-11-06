package kr.ansimzip.registry.parser;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

/**
 * 한 출처(주요 등기사항 요약 페이지 또는 전부증명서 본문)에서 읽은 값.
 *
 * <p>그 출처에 아예 없는 값은 null 이다. 예: 요약 페이지에는 "신청사건 처리중" 표시나 말소된 순위가 없다.
 *
 * <p><b>{@code ownerNames} 는 실명이다.</b> 집주인 이름 대조(와 이후 해시)에만 쓰고 응답 · 로그 · DB 에 그대로 내보내지 않는다. 그래서
 * {@link #toString()} 에서 뺀다.
 *
 * @param issuedAtHasTime 발급본처럼 "발행일"만 있으면 false (issuedAt 은 그날 0시)
 * @param jibun 머리글의 법정동 + 본번지(예: "구산동 26-21"). 상세주소 대조용
 * @param ownerNames 갑구 마지막 유효한 소유권 등기의 소유자·공유자·수탁자 이름
 * @param ownerTransferReceiptNos 갑구의 말소되지 않은 소유권 등기(보존·이전) 접수번호. 늘었으면 소유자가 바뀐 것이다. 요약 페이지는 null
 * @param canceledRanks 실선 말소되었거나 "N번…말소" 등기로 지워진 순위번호
 * @param trustCanceledRanks "N번신탁등기말소"로 신탁만 지워진 순위번호(소유권 이전 자체는 유효)
 * @param subRanks 부기·변경 순위번호(예: 2-1, 16-1)
 */
public record RegistrySource(
        Origin origin,
        OffsetDateTime issuedAt,
        boolean issuedAtHasTime,
        Boolean pendingApplication,
        Boolean hasTrust,
        Integer ownerCount,
        String jibun,
        String dong,
        String ho,
        List<String> ownerNames,
        List<String> ownerTransferReceiptNos,
        List<MortgageItem> mortgages,
        List<RestrictionItem> restrictions,
        Map<RegistrySection, List<String>> canceledRanks,
        Map<RegistrySection, List<String>> trustCanceledRanks,
        Map<RegistrySection, List<String>> subRanks) {

    public enum Origin {
        SUMMARY,
        BODY
    }

    /** 금액을 못 읽은 근저당이 있으면 null. 0 과 "모름"을 섞지 않으려고. */
    public Long maxClaimTotal() {
        long total = 0;
        for (MortgageItem m : mortgages) {
            if (m.maxClaimAmount() == null) {
                return null;
            }
            total += m.maxClaimAmount();
        }
        return total;
    }

    /** 실명이 로그·예외 메시지로 새지 않게 이름은 개수만 남긴다. */
    @Override
    public String toString() {
        return "RegistrySource[origin=%s, issuedAt=%s, mortgages=%d, restrictions=%d, owners=%d]"
                .formatted(
                        origin,
                        issuedAt,
                        mortgages.size(),
                        restrictions.size(),
                        ownerNames == null ? 0 : ownerNames.size());
    }
}
