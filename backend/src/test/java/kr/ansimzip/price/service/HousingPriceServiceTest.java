package kr.ansimzip.price.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import kr.ansimzip.price.client.TradeClient;
import kr.ansimzip.price.client.VworldPriceClient;
import kr.ansimzip.price.domain.HouseType;
import kr.ansimzip.price.domain.OfficialPriceStatus;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/** 새·옛 법정동코드를 함께 부를 때의 공시가격 상태 (API.md 8-9). 값은 모두 가짜다. */
class HousingPriceServiceTest {

    private static final String NEW_ADM = "1100000001";
    private static final String OLD_ADM = "1100000000";
    private static final String PNU = NEW_ADM + "100120003";

    @Test
    void 새_코드는_장애이고_옛_코드가_0건이면_UNAVAILABLE() {
        var service =
                service(
                        (pnu, dong, ho) ->
                                pnu.startsWith(NEW_ADM)
                                        ? VworldPriceClient.Result.unavailable()
                                        : new VworldPriceClient.Result(
                                                VworldPriceClient.Status.NOT_FOUND, List.of()));

        assertThat(service.lookup(query()).officialPriceStatus())
                .isEqualTo(OfficialPriceStatus.UNAVAILABLE);
    }

    @Test
    void 둘_다_0건이면_NOT_FOUND() {
        var service =
                service(
                        (pnu, dong, ho) ->
                                new VworldPriceClient.Result(
                                        VworldPriceClient.Status.NOT_FOUND, List.of()));

        assertThat(service.lookup(query()).officialPriceStatus())
                .isEqualTo(OfficialPriceStatus.NOT_FOUND);
    }

    @Test
    void 옛_코드에만_값이_있어도_가장_최근_연도를_쓴다() {
        var service =
                service(
                        (pnu, dong, ho) ->
                                pnu.startsWith(OLD_ADM)
                                        ? new VworldPriceClient.Result(
                                                VworldPriceClient.Status.FOUND,
                                                List.of(
                                                        new VworldPriceClient.Row(
                                                                90_000_000L,
                                                                2025,
                                                                "",
                                                                "302",
                                                                "2025-04-30"),
                                                        new VworldPriceClient.Row(
                                                                100_000_000L,
                                                                2026,
                                                                "",
                                                                "302",
                                                                "2026-04-29")))
                                        : VworldPriceClient.Result.unavailable());

        var result = service.lookup(query());
        assertThat(result.officialPriceStatus()).isEqualTo(OfficialPriceStatus.FOUND);
        assertThat(result.officialPrice()).isEqualTo(100_000_000L);
        assertThat(result.baseYear()).isEqualTo(2026);
        assertThat(result.depositRatio()).isEqualTo(150.0);
    }

    private static HousingPriceService service(VworldPriceClient vworld) {
        TradeClient noTrades = (type, lawdCd, month) -> List.of();
        // Redis 없이: 캐시가 실패하면 바로 부르는 경로를 탄다
        TradeCache cache = new TradeCache(null, JsonMapper.builder().build());
        AdmCodeMap codes = new AdmCodeMap(Map.of(NEW_ADM, List.of(OLD_ADM)));
        Clock clock = Clock.fixed(Instant.parse("2026-11-03T00:00:00Z"), ZoneId.of("Asia/Seoul"));
        return new HousingPriceService(vworld, noTrades, cache, codes, null, clock);
    }

    private static HousingPriceService.Query query() {
        return new HousingPriceService.Query(
                HouseType.VILLA,
                PNU,
                "11000",
                "서울특별시 가나구 다라동 12-3",
                null,
                "302",
                150_000_000L,
                null,
                null,
                null);
    }
}
