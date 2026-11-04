package kr.ansimzip.registry.parser;

import java.time.LocalDate;

/**
 * 말소되지 않은 근저당 한 건. 근저당권자 이름은 담지 않는다(API.md 8-7).
 *
 * @param maxClaimAmount 변경 등기(예: 16-1 근저당권변경)가 있으면 변경 후 금액. 못 읽으면 null
 */
public record MortgageItem(
        String rankNo, LocalDate receiptDate, String receiptNo, Long maxClaimAmount) {}
