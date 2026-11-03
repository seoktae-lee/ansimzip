package kr.ansimzip.price.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import javax.xml.parsers.DocumentBuilderFactory;
import kr.ansimzip.price.client.TradeClient.Trade;
import kr.ansimzip.price.client.VworldPriceClient.Status;
import kr.ansimzip.price.service.HousingPriceService;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;

/** 브이월드 · 실거래 응답 해석과 같은 건물 판정 (API.md 8-9). 값은 모두 가짜다. */
class PriceParsingTest {

    @Test
    void 브이월드_field_가_있으면_FOUND_로_줄을_읽는다() {
        String json =
                """
                {"apartHousingPrices" : {"field" : [
                  {"stdrYear" : "2025", "pblntfPc" : "123000000", "dongNm" : "", "hoNm" : "302", "lastUpdtDt" : "2025-04-30"},
                  {"stdrYear" : "2026", "pblntfPc" : "130000000", "dongNm" : "", "hoNm" : "302", "lastUpdtDt" : "2026-04-29"}
                ], "pageNo" : "1", "resultCode" : "", "totalCount" : "2", "resultMsg" : ""}}
                """;
        var r = VworldApiClient.parse(json.getBytes(StandardCharsets.UTF_8));

        assertThat(r.status()).isEqualTo(Status.FOUND);
        assertThat(r.rows()).hasSize(2);
        assertThat(r.rows().get(1).price()).isEqualTo(130_000_000L);
    }

    @Test
    void 브이월드_숫자를_못_읽는_줄만_건너뛰고_모두_못_읽으면_UNAVAILABLE() {
        String oneBad =
                """
                {"apartHousingPrices" : {"field" : [
                  {"stdrYear" : "2026", "pblntfPc" : "-", "dongNm" : "", "hoNm" : "302", "lastUpdtDt" : "2026-04-29"},
                  {"stdrYear" : "2025", "pblntfPc" : "123000000", "dongNm" : "", "hoNm" : "302", "lastUpdtDt" : "2025-04-30"}
                ], "resultCode" : ""}}
                """;
        String allBad =
                """
                {"apartHousingPrices" : {"field" : [
                  {"stdrYear" : "올해", "pblntfPc" : "-", "dongNm" : "", "hoNm" : "302", "lastUpdtDt" : ""}
                ], "resultCode" : ""}}
                """;

        var partial = VworldApiClient.parse(oneBad.getBytes(StandardCharsets.UTF_8));
        assertThat(partial.status()).isEqualTo(Status.FOUND);
        assertThat(partial.rows())
                .singleElement()
                .satisfies(r -> assertThat(r.stdrYear()).isEqualTo(2025));
        assertThat(VworldApiClient.parse(allBad.getBytes(StandardCharsets.UTF_8)).status())
                .isEqualTo(Status.UNAVAILABLE);
    }

    @Test
    void 브이월드_response_는_totalCount_0_일_때만_NOT_FOUND() {
        String zero =
                "{\"response\" : {\"pageNo\" : \"1\", \"resultCode\" : \"\", \"totalCount\" : \"0\"}}";
        String odd = "{\"response\" : {\"status\" : \"ERROR\"}}";

        assertThat(VworldApiClient.parse(zero.getBytes(StandardCharsets.UTF_8)).status())
                .isEqualTo(Status.NOT_FOUND);
        assertThat(VworldApiClient.parse(odd.getBytes(StandardCharsets.UTF_8)).status())
                .isEqualTo(Status.UNAVAILABLE);
    }

    @Test
    void 실거래_금액을_못_읽으면_그_줄은_빼고_층을_못_읽으면_층만_비운다() throws Exception {
        Trade badAmount =
                MolitTradeClient.toTrade(
                        item(
                                "<item><dealAmount>-</dealAmount><dealYear>2026</dealYear><dealMonth>9</dealMonth>"
                                        + "<dealDay>14</dealDay></item>"));
        Trade badFloor =
                MolitTradeClient.toTrade(
                        item(
                                "<item><dealAmount>10,000</dealAmount><dealYear>2026</dealYear><dealMonth>9</dealMonth>"
                                        + "<dealDay>14</dealDay><floor>1층</floor><umdNm>다라동</umdNm><jibun>1</jibun></item>"));

        assertThat(badAmount).isNull();
        assertThat(badFloor.floor()).isNull();
        assertThat(badFloor.dealAmount()).isEqualTo(100_000_000L);
    }

    private static Element item(String xml) throws Exception {
        return DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)))
                .getDocumentElement();
    }

    @Test
    void 브이월드_0건과_키_오류를_구분한다() {
        assertThat(
                        VworldApiClient.parse(
                                        "{\"response\": {\"totalCount\": \"0\"}}"
                                                .getBytes(StandardCharsets.UTF_8))
                                .status())
                .isEqualTo(Status.NOT_FOUND);
        assertThat(
                        VworldApiClient.parse(
                                        "{\"apartHousingPrices\": {\"resultCode\": \"INCORRECT_KEY\"}}"
                                                .getBytes(StandardCharsets.UTF_8))
                                .status())
                .isEqualTo(Status.UNAVAILABLE);
    }

    @Test
    void 실거래_XML_한_줄을_원_단위로_읽고_공백_칸을_비운다() throws Exception {
        String xml =
                "<item><dealAmount>   36,900</dealAmount><dealYear>2026</dealYear><dealMonth>9</dealMonth>"
                        + "<dealDay>14</dealDay><floor>-1</floor><excluUseAr>49.93</excluUseAr>"
                        + "<umdNm>다라동</umdNm><jibun>12-3</jibun><cdealType> </cdealType></item>";
        Element item =
                DocumentBuilderFactory.newInstance()
                        .newDocumentBuilder()
                        .parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)))
                        .getDocumentElement();

        Trade t = MolitTradeClient.toTrade(item);

        assertThat(t.dealAmount()).isEqualTo(369_000_000L);
        assertThat(t.dealDate()).isEqualTo(LocalDate.of(2026, 9, 14));
        assertThat(t.floor()).isEqualTo(-1);
        assertThat(t.canceled()).isFalse();
    }

    @Test
    void 같은_건물은_동_이름과_지번이_온전한_단어로_있어야_한다() {
        String address = "서울특별시 가나구 다라동 12-3 가나빌라";

        assertThat(HousingPriceService.sameBuilding(address, trade("다라동", "12-3"))).isTrue();
        assertThat(HousingPriceService.sameBuilding(address, trade("마바동", "12-3"))).isFalse();
        assertThat(HousingPriceService.sameBuilding(address, trade("다라동", "12-30"))).isFalse();
        assertThat(HousingPriceService.sameBuilding(address, trade("다라동", "2-3"))).isFalse();
    }

    @Test
    void 보증금_비율은_소수_첫째_자리에서_반올림한다() {
        assertThat(HousingPriceService.ratio(200_000_000L, 230_000_000L)).isEqualTo(87.0);
        assertThat(HousingPriceService.ratio(215_000_000L, 130_000_000L)).isEqualTo(165.4);
        assertThat(HousingPriceService.ratio(100_000_000L, null)).isNull();
    }

    private static Trade trade(String umd, String jibun) {
        return new Trade(LocalDate.of(2026, 1, 1), 3, 1L, new BigDecimal("30"), umd, jibun, false);
    }
}
