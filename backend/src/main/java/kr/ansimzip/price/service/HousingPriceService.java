package kr.ansimzip.price.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Pattern;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.price.client.TradeClient;
import kr.ansimzip.price.client.TradeClient.Trade;
import kr.ansimzip.price.client.TradeUnavailableException;
import kr.ansimzip.price.client.VworldPriceClient;
import kr.ansimzip.price.domain.HouseType;
import kr.ansimzip.price.domain.OfficialPriceStatus;
import kr.ansimzip.price.domain.OfficialPriceType;
import kr.ansimzip.price.dto.HousingPriceResponse;
import kr.ansimzip.price.officetel.OfficetelLookup;
import org.springframework.stereotype.Service;

/**
 * 공시가격 · 보증금 비율 · 같은 건물 실거래 (API.md 8-9). 가격을 추정하지 않는다: 공시된 값끼리의 비율과 실제 거래 기록만.
 *
 * <p>빌라 · 아파트는 브이월드 공동주택가격, 오피스텔은 적재한 국세청 기준시가(V13, {@link OfficetelLookup}).
 */
@Service
public class HousingPriceService {

    private static final int TRADE_MONTHS = 12;
    private static final BigDecimal AREA_TOLERANCE = new BigDecimal("3");

    private final VworldPriceClient vworld;
    private final TradeClient trades;
    private final TradeCache cache;
    private final AdmCodeMap codeMap;
    private final OfficetelLookup officetel;
    private final Clock clock;

    public HousingPriceService(
            VworldPriceClient vworld,
            TradeClient trades,
            TradeCache cache,
            AdmCodeMap codeMap,
            OfficetelLookup officetel,
            Clock clock) {
        this.vworld = vworld;
        this.trades = trades;
        this.cache = cache;
        this.codeMap = codeMap;
        this.officetel = officetel;
        this.clock = clock;
    }

    public HousingPriceResponse lookup(Query q) {
        if (q.houseType() == HouseType.OFFICETEL) {
            var found = officetel.find(q.pnu(), q.dong(), q.ho(), q.buildingName(), q.unitId());
            return new HousingPriceResponse(
                    q.houseType(),
                    q.deposit(),
                    found.price(),
                    found.status(),
                    OfficialPriceType.NTS_STANDARD_PRICE,
                    found.candidates(),
                    found.baseYear(),
                    ratio(q.deposit(), found.price()),
                    trades(q));
        }
        Official official = official(q);
        Long price = official.row() == null ? null : official.row().price();
        return new HousingPriceResponse(
                q.houseType(),
                q.deposit(),
                price,
                official.status(),
                OfficialPriceType.PUBLIC_HOUSING_PRICE,
                List.of(),
                official.row() == null ? null : official.row().stdrYear(),
                ratio(q.deposit(), price),
                trades(q));
    }

    // ── 공시가격 ──

    private record Official(OfficialPriceStatus status, VworldPriceClient.Row row) {}

    /** 새 pnu + 옛 코드 pnu 로 모두 불러 합친 뒤 가장 최근 연도(같은 연도면 lastUpdtDt 늦은 줄). */
    private Official official(Query q) {
        List<String> pnus = new ArrayList<>();
        pnus.add(q.pnu());
        for (String old : codeMap.oldCodes(q.pnu().substring(0, 10))) {
            pnus.add(old + q.pnu().substring(10));
        }
        List<VworldPriceClient.Row> rows = new ArrayList<>();
        boolean anyUnavailable = false;
        for (String pnu : pnus) {
            VworldPriceClient.Result r = fetchWithDong(pnu, q.dong(), q.ho());
            if (r.status() == VworldPriceClient.Status.UNAVAILABLE) {
                anyUnavailable = true;
            }
            rows.addAll(r.rows());
        }
        if (rows.isEmpty()) {
            // 하나라도 못 물어봤으면 "공시가격 없는 집"이라고 단정하지 않는다
            return new Official(
                    anyUnavailable
                            ? OfficialPriceStatus.UNAVAILABLE
                            : OfficialPriceStatus.NOT_FOUND,
                    null);
        }
        VworldPriceClient.Row latest =
                rows.stream()
                        .max(
                                Comparator.comparingInt(VworldPriceClient.Row::stdrYear)
                                        .thenComparing(VworldPriceClient.Row::lastUpdtDt))
                        .orElseThrow();
        return new Official(OfficialPriceStatus.FOUND, latest);
    }

    /**
     * 동 이름 형식이 건물마다 달라(401동 · 가 · B · 빈 값) 입력 그대로 부르고, 0건이면 뒤에 "동"을 붙여 한 번 더. 동을 비우면 호만 보내고 dongNm
     * 이 빈 줄만 쓴다.
     */
    private VworldPriceClient.Result fetchWithDong(String pnu, String dong, String ho) {
        if (dong == null || dong.isBlank()) {
            VworldPriceClient.Result r = vworld.fetch(pnu, null, ho);
            List<VworldPriceClient.Row> noDong =
                    r.rows().stream().filter(row -> row.dongNm().isBlank()).toList();
            VworldPriceClient.Status status =
                    noDong.isEmpty() && r.status() == VworldPriceClient.Status.FOUND
                            ? VworldPriceClient.Status.NOT_FOUND
                            : r.status();
            return new VworldPriceClient.Result(status, noDong);
        }
        String d = dong.trim();
        VworldPriceClient.Result r = vworld.fetch(pnu, d, ho);
        if (r.status() == VworldPriceClient.Status.NOT_FOUND && !d.endsWith("동")) {
            return vworld.fetch(pnu, d + "동", ho);
        }
        return r;
    }

    /** deposit ÷ officialPrice × 100, 소수 첫째 자리 반올림. 공시가격 없으면 null. */
    public static Double ratio(long deposit, Long officialPrice) {
        if (officialPrice == null || officialPrice <= 0) {
            return null;
        }
        return BigDecimal.valueOf(deposit)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(officialPrice), 1, RoundingMode.HALF_UP)
                .doubleValue();
    }

    // ── 실거래 ──

    /** 지난달까지 12개월. 달마다 가상 스레드로 병렬 호출. */
    private HousingPriceResponse.Trades trades(Query q) {
        YearMonth to = YearMonth.now(clock).minusMonths(1);
        YearMonth from = to.minusMonths(TRADE_MONTHS - 1);
        List<Trade> all = new ArrayList<>();
        try (ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<List<Trade>>> futures = new ArrayList<>();
            for (YearMonth m = from; !m.isAfter(to); m = m.plusMonths(1)) {
                YearMonth month = m;
                futures.add(
                        pool.submit(
                                () ->
                                        cache.get(
                                                q.houseType(),
                                                q.lawdCd(),
                                                month,
                                                () ->
                                                        trades.fetch(
                                                                q.houseType(),
                                                                q.lawdCd(),
                                                                month))));
            }
            for (Future<List<Trade>> f : futures) {
                all.addAll(f.get());
            }
        } catch (ExecutionException e) {
            if (e.getCause() instanceof TradeUnavailableException) {
                // 거래 0건으로 보이면 안 되므로 실패로 알린다 (API.md 8-9)
                throw new ApiException(ErrorCode.EXTERNAL_API_FAILED);
            }
            throw new ApiException(ErrorCode.INTERNAL_ERROR, "실거래 조회 실패", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ApiException(ErrorCode.EXTERNAL_API_TIMEOUT);
        }
        List<HousingPriceResponse.Item> items =
                all.stream()
                        .filter(t -> !t.canceled())
                        .filter(t -> sameBuilding(q.jibunAddress(), t))
                        .filter(t -> nearArea(q.exclusiveArea(), t.exclusiveArea()))
                        .sorted(Comparator.comparing(Trade::dealDate).reversed())
                        .map(
                                t ->
                                        new HousingPriceResponse.Item(
                                                t.dealDate(),
                                                t.floor(),
                                                t.dealAmount(),
                                                t.exclusiveArea()))
                        .toList();
        return new HousingPriceResponse.Trades(from.toString(), to.toString(), items);
    }

    /**
     * lawdCd 는 시·군·구까지라 지번만 보면 다른 동 건물이 섞인다(같은 구에 같은 지번이 두 동에 있을 수 있음). 지번 주소에 "{umdNm} {jibun}"이
     * 온전한 단어로 들어 있는 거래만 쓴다.
     */
    public static boolean sameBuilding(String jibunAddress, Trade t) {
        if (jibunAddress == null || t.umdNm().isBlank() || t.jibun().isBlank()) {
            return false;
        }
        String address = " " + jibunAddress.trim().replaceAll("\\s+", " ") + " ";
        String needle = t.umdNm().trim().replaceAll("\\s+", " ") + " " + t.jibun().trim();
        return Pattern.compile("\\s" + Pattern.quote(needle) + "\\s").matcher(address).find();
    }

    private static boolean nearArea(BigDecimal wanted, BigDecimal actual) {
        if (wanted == null) {
            return true;
        }
        return actual != null && actual.subtract(wanted).abs().compareTo(AREA_TOLERANCE) <= 0;
    }

    /** 컨트롤러에서 검증한 조회 조건. */
    public record Query(
            HouseType houseType,
            String pnu,
            String lawdCd,
            String jibunAddress,
            String dong,
            String ho,
            long deposit,
            BigDecimal exclusiveArea,
            String buildingName,
            Long unitId) {}
}
