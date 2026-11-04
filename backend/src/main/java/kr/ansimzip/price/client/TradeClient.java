package kr.ansimzip.price.client;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import kr.ansimzip.price.domain.HouseType;

/** 국토부 매매 실거래 (API.md 8-9). 한 번에 한 달. */
public interface TradeClient {

    /**
     * @throws TradeUnavailableException 키 오류 · 장애. "거래 0건"으로 보이면 안 된다
     */
    List<Trade> fetch(HouseType type, String lawdCd, YearMonth month);

    /**
     * @param dealAmount 원
     * @param floor 지하는 음수, 없으면 null
     * @param canceled 해제 거래(cdealType "O")
     */
    record Trade(
            LocalDate dealDate,
            Integer floor,
            long dealAmount,
            BigDecimal exclusiveArea,
            String umdNm,
            String jibun,
            boolean canceled) {}
}
