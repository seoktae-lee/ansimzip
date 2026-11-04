package kr.ansimzip.price.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import kr.ansimzip.price.domain.HouseType;
import kr.ansimzip.price.domain.OfficialPriceStatus;
import kr.ansimzip.price.domain.OfficialPriceType;

/** {@code GET /housing-prices} 응답 (API.md 8-9). 평균은 보내지 않는다(가격 추정 금지). */
public record HousingPriceResponse(
        HouseType houseType,
        long deposit,
        Long officialPrice,
        OfficialPriceStatus officialPriceStatus,
        OfficialPriceType officialPriceType,
        List<Candidate> candidates,
        Integer baseYear,
        Double depositRatio,
        Trades trades) {

    /** 오피스텔 {@code AMBIGUOUS} 후보. 빌라·아파트는 항상 빈 목록 */
    public record Candidate(
            String unitId,
            String buildingName,
            Integer floor,
            String ho,
            BigDecimal exclusiveArea,
            BigDecimal sharedArea,
            Long officialPrice) {}

    /**
     * @param from · to "2025-11" 형식
     */
    public record Trades(String from, String to, List<Item> items) {}

    public record Item(
            LocalDate dealDate, Integer floor, long dealAmount, BigDecimal exclusiveArea) {}
}
