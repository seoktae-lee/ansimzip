package kr.ansimzip.price.officetel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import kr.ansimzip.price.domain.OfficialPriceStatus;
import kr.ansimzip.price.dto.HousingPriceResponse.Candidate;
import kr.ansimzip.price.service.AdmCodeMap;
import org.springframework.stereotype.Component;

/** 오피스텔 기준시가 찾기 (API.md 8-9 "조회 순서"). 다른 건물이나 다른 호의 값을 보여줄 수 있는 경우에는 고르지 않고 후보로 돌려준다. */
@Component
public class OfficetelLookup {

    private final OfficetelStore store;
    private final AdmCodeMap codeMap;

    public OfficetelLookup(OfficetelStore store, AdmCodeMap codeMap) {
        this.store = store;
        this.codeMap = codeMap;
    }

    /**
     * @param price {@code FOUND} 일 때만
     * @param baseYear 고시일의 연도. 적재한 값이 없으면 null
     */
    public record Result(
            OfficialPriceStatus status, Long price, Integer baseYear, List<Candidate> candidates) {

        static Result notFound(Integer baseYear) {
            return new Result(OfficialPriceStatus.NOT_FOUND, null, baseYear, List.of());
        }
    }

    public Result find(String pnu, String dong, String ho, String buildingName, Long unitId) {
        var latest = store.latestNoticeDate();
        if (latest.isEmpty()) {
            // 서버에 파일을 아직 적재하지 않았다. "기준시가 없는 집"으로 단정하지 않는다
            return new Result(OfficialPriceStatus.UNAVAILABLE, null, null, List.of());
        }
        var date = latest.get();
        int year = date.getYear();
        List<String> admCds = new ArrayList<>();
        admCds.add(pnu.substring(0, 10));
        admCds.addAll(codeMap.oldCodes(pnu.substring(0, 10)));

        if (unitId != null) {
            // 후보에서 고른 행. 내 주소의 법정동 밖 행은 받지 않는다
            Optional<OfficetelStore.Unit> picked =
                    store.unit(unitId)
                            .filter(u -> u.noticeDate().equals(date))
                            .filter(u -> admCds.contains(u.sourceAdmCd()));
            Long price = picked.map(OfficetelLookup::price).orElse(null);
            return price == null
                    ? Result.notFound(year)
                    : new Result(OfficialPriceStatus.FOUND, price, year, List.of());
        }

        String hoNorm = OfficetelNames.ho(ho);
        String dongNorm = OfficetelNames.dong(dong);
        List<String> pnus = admCds.stream().map(code -> code + pnu.substring(10)).toList();

        if (store.hasBuilding(date, pnus)) {
            List<OfficetelStore.Unit> units =
                    store.unitsByPnu(date, pnus, hoNorm).stream()
                            .filter(u -> sameDong(u, dongNorm))
                            .toList();
            if (units.isEmpty()) {
                // 파일의 약 4%는 호 칸에 층을 빼고 적었다(8층 "13"). 813 → (8, 13) · (81, 3) 처럼 나눠 같은 건물에서만 찾는다
                units =
                        store.unitsByPnuFloorHo(date, pnus, floorSplits(hoNorm)).stream()
                                .filter(u -> sameDong(u, dongNorm))
                                .toList();
            }
            return judge(units, year);
        }

        // 지번으로 건물을 못 찾았다(가,확정예정지번 등). 같은 이름의 건물은 다른 건물일 수 있어 자동으로 정하지 않는다
        String nameNorm = OfficetelNames.name(buildingName);
        if (nameNorm.isEmpty()) return Result.notFound(year);
        List<OfficetelStore.Unit> byName =
                store.unitsByName(date, admCds, nameNorm, hoNorm).stream()
                        .filter(u -> sameDong(u, dongNorm))
                        .filter(u -> price(u) != null)
                        .toList();
        if (byName.isEmpty()) return Result.notFound(year);
        return new Result(
                OfficialPriceStatus.AMBIGUOUS,
                null,
                year,
                byName.stream().map(OfficetelLookup::candidate).toList());
    }

    /** "813" → [8, 13], [81, 3]. 숫자 3자리 이상만 */
    static List<String[]> floorSplits(String hoNorm) {
        List<String[]> out = new ArrayList<>();
        if (!hoNorm.matches("\\d{3,6}")) return out;
        for (int i = 1; i < hoNorm.length(); i++) {
            String floor = hoNorm.substring(0, i).replaceFirst("^0+", "");
            String ho = OfficetelNames.ho(hoNorm.substring(i));
            if (!floor.isEmpty()) out.add(new String[] {floor, ho});
        }
        return out;
    }

    /** 0건 NOT_FOUND, 값이 하나로 모이면 FOUND, 값이 다르면 AMBIGUOUS (평균을 내지 않는다) */
    private static Result judge(List<OfficetelStore.Unit> units, int year) {
        // 공유면적이 빈 행은 면적 일부로 계산하게 되므로 쓰지 않는다
        List<OfficetelStore.Unit> priced = units.stream().filter(u -> price(u) != null).toList();
        if (priced.isEmpty()) return Result.notFound(year);
        Set<Long> prices = new LinkedHashSet<>();
        priced.forEach(u -> prices.add(price(u)));
        if (prices.size() == 1) {
            return new Result(OfficialPriceStatus.FOUND, prices.iterator().next(), year, List.of());
        }
        return new Result(
                OfficialPriceStatus.AMBIGUOUS,
                null,
                year,
                priced.stream().map(OfficetelLookup::candidate).toList());
    }

    /** 동 이름이 없는 건물은 호만으로 찾는다. 동을 비운 요청은 모든 동의 같은 호가 후보다 */
    private static boolean sameDong(OfficetelStore.Unit u, String dongNorm) {
        if (dongNorm.isEmpty() || !u.buildingHasDong()) return true;
        return dongNorm.equals(u.dongNorm());
    }

    /** ㎡당 단가 × (전용 + 공유). 2026 고시분은 늘 원 단위로 떨어진다 (API.md 8-9) */
    static Long price(OfficetelStore.Unit u) {
        if (u.sharedArea() == null) return null;
        return BigDecimal.valueOf(u.pricePerM2())
                .multiply(u.exclusiveArea().add(u.sharedArea()))
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    private static Candidate candidate(OfficetelStore.Unit u) {
        return new Candidate(
                Long.toString(u.id()),
                u.buildingName(),
                floor(u.floorType(), u.floorRaw()),
                u.hoRaw(),
                u.exclusiveArea(),
                u.sharedArea(),
                price(u));
    }

    /** 지하층은 음수. 숫자가 아니면 null */
    static Integer floor(String type, String raw) {
        String digits = raw == null ? "" : raw.replaceAll("[^0-9]", "");
        if (digits.isEmpty() || digits.length() > 3) return null;
        int n = Integer.parseInt(digits);
        return type != null && type.contains("지하") ? -n : n;
    }
}
