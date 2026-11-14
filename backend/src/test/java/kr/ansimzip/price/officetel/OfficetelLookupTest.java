package kr.ansimzip.price.officetel;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import kr.ansimzip.price.domain.OfficialPriceStatus;
import kr.ansimzip.price.service.AdmCodeMap;
import org.junit.jupiter.api.Test;

/** 오피스텔 기준시가 조회 순서와 판정 (API.md 8-9). 값은 모두 가짜다. */
class OfficetelLookupTest {

    private static final LocalDate NOTICE = LocalDate.of(2026, 1, 1);
    private static final String ADM = "1100000001";
    private static final String OLD_ADM = "1100000000";
    private static final String PNU = ADM + "107050001";

    @Test
    void 한_행이면_단가_곱하기_전용_더하기_공유() {
        var store = new FakeStore();
        store.add(PNU, "가나오피스텔", unit(1, "", "4", "401", 3_096_000, "50.300", "51.490"));

        var r = lookup(store).find(PNU, null, "401", null, null);

        assertThat(r.status()).isEqualTo(OfficialPriceStatus.FOUND);
        assertThat(r.price()).isEqualTo(315_141_840L);
        assertThat(r.baseYear()).isEqualTo(2026);
    }

    @Test
    void 여러_행이어도_값이_같으면_FOUND_다르면_AMBIGUOUS_평균을_내지_않는다() {
        var same = new FakeStore();
        same.add(PNU, "가나", unit(1, "", "4", "401", 1_000_000, "10.000", "5.000"));
        same.add(PNU, "가나", unit(2, "", "4", "401", 1_000_000, "10.000", "5.000"));
        assertThat(lookup(same).find(PNU, null, "401", null, null).price()).isEqualTo(15_000_000L);

        var differ = new FakeStore();
        differ.add(PNU, "가나", unit(1, "", "4", "401", 1_000_000, "10.000", "5.000"));
        differ.add(PNU, "가나", unit(2, "", "5", "401", 2_000_000, "10.000", "5.000"));
        var r = lookup(differ).find(PNU, null, "401", null, null);
        assertThat(r.status()).isEqualTo(OfficialPriceStatus.AMBIGUOUS);
        assertThat(r.price()).isNull();
        assertThat(r.candidates()).hasSize(2);
        assertThat(r.candidates().get(1).officialPrice()).isEqualTo(30_000_000L);
        assertThat(r.candidates().get(1).floor()).isEqualTo(5);
    }

    @Test
    void 공유면적이_비면_계산하지_않고_NOT_FOUND() {
        var store = new FakeStore();
        store.add(PNU, "가나", unit(1, "", "4", "401", 1_000_000, "10.000", null));

        assertThat(lookup(store).find(PNU, null, "401", null, null).status())
                .isEqualTo(OfficialPriceStatus.NOT_FOUND);
    }

    @Test
    void 동이_있는_건물은_동으로_거르고_동이_없는_건물은_호만_본다() {
        var store = new FakeStore();
        store.add(PNU, "가나", unit(1, "A", "3", "301", 1_000_000, "10.000", "5.000"));
        store.add(PNU, "가나", unit(2, "B", "3", "301", 2_000_000, "10.000", "5.000"));

        assertThat(lookup(store).find(PNU, "A동", "301", null, null).price()).isEqualTo(15_000_000L);
        assertThat(lookup(store).find(PNU, "C", "301", null, null).status())
                .isEqualTo(OfficialPriceStatus.NOT_FOUND);
        // 동을 비우면 두 동의 같은 호가 후보
        assertThat(lookup(store).find(PNU, "", "301", null, null).status())
                .isEqualTo(OfficialPriceStatus.AMBIGUOUS);

        var noDong = new FakeStore();
        noDong.add(PNU, "가나", unit(1, "", "3", "301", 1_000_000, "10.000", "5.000"));
        assertThat(lookup(noDong).find(PNU, "101", "301", null, null).status())
                .isEqualTo(OfficialPriceStatus.FOUND);
    }

    @Test
    void 호_칸에_층을_뺀_건물은_층과_호로_나눠_찾는다() {
        var store = new FakeStore();
        store.add(PNU, "가나", unit(1, "", "8", "13", 1_000_000, "10.000", "5.000"));
        store.add(PNU, "가나", unit(2, "", "9", "13", 2_000_000, "10.000", "5.000"));

        var r = lookup(store).find(PNU, null, "813", null, null);

        assertThat(r.status()).isEqualTo(OfficialPriceStatus.FOUND);
        assertThat(r.price()).isEqualTo(15_000_000L);
    }

    @Test
    void 옛_법정동코드로_적재된_건물도_찾는다() {
        var store = new FakeStore();
        store.add(
                OLD_ADM + PNU.substring(10),
                "가나",
                unit(1, "", "4", "401", 1_000_000, "1.000", "1.000"));

        assertThat(lookup(store).find(PNU, null, "401", null, null).status())
                .isEqualTo(OfficialPriceStatus.FOUND);
    }

    @Test
    void 지번으로_못_찾으면_같은_이름_건물을_후보로만_준다() {
        var store = new FakeStore();
        store.add(null, "역삼 타워", unit(1, "", "4", "401", 1_000_000, "10.000", "5.000"));
        store.admOf.put(1L, ADM);

        var r = lookup(store).find(PNU, null, "401", "역삼타워", null);

        // 한 건이어도 다른 건물일 수 있어 자동으로 정하지 않는다
        assertThat(r.status()).isEqualTo(OfficialPriceStatus.AMBIGUOUS);
        assertThat(r.candidates())
                .singleElement()
                .satisfies(c -> assertThat(c.unitId()).isEqualTo("1"));
        assertThat(lookup(store).find(PNU, null, "401", null, null).status())
                .isEqualTo(OfficialPriceStatus.NOT_FOUND);
    }

    @Test
    void 후보에서_고른_행은_내_법정동_안에서만_받는다() {
        var store = new FakeStore();
        store.add(PNU, "가나", unit(7, "", "4", "401", 1_000_000, "10.000", "5.000"));
        store.add(
                "2200000000107050001",
                "다른곳",
                unit(8, "", "4", "401", 9_000_000, "10.000", "5.000"));

        assertThat(lookup(store).find(PNU, null, "401", null, 7L).price()).isEqualTo(15_000_000L);
        assertThat(lookup(store).find(PNU, null, "401", null, 8L).status())
                .isEqualTo(OfficialPriceStatus.NOT_FOUND);
    }

    @Test
    void 아직_적재하지_않았으면_없는_집으로_단정하지_않는다() {
        assertThat(lookup(new FakeStore()).find(PNU, null, "401", null, null).status())
                .isEqualTo(OfficialPriceStatus.UNAVAILABLE);
    }

    @Test
    void 지하층은_음수_층() {
        assertThat(OfficetelLookup.floor("지하층", "1")).isEqualTo(-1);
        assertThat(OfficetelLookup.floor("지상층", "12")).isEqualTo(12);
        assertThat(OfficetelLookup.floor("지상층", "옥탑")).isNull();
    }

    private static OfficetelLookup lookup(OfficetelStore store) {
        return new OfficetelLookup(store, new AdmCodeMap(Map.of(ADM, List.of(OLD_ADM))));
    }

    private record Row(String pnu, String name, Spec spec) {}

    private record Spec(
            long id,
            String dong,
            String floor,
            String ho,
            long price,
            String excl,
            String shared) {}

    private static Spec unit(
            long id, String dong, String floor, String ho, long price, String excl, String shared) {
        return new Spec(id, dong, floor, ho, price, excl, shared);
    }

    /** 실제 DB 대신. 조회 조건은 JdbcOfficetelStore 의 SQL 과 같은 뜻으로 거른다 */
    private static final class FakeStore implements OfficetelStore {
        final List<Row> rows = new ArrayList<>();
        final Map<Long, String> admOf = new java.util.HashMap<>();

        void add(String pnu, String name, Spec spec) {
            rows.add(new Row(pnu, name, spec));
            if (pnu != null) admOf.put(spec.id(), pnu.substring(0, 10));
        }

        @Override
        public Optional<LocalDate> latestNoticeDate() {
            return rows.isEmpty() ? Optional.empty() : Optional.of(NOTICE);
        }

        @Override
        public boolean hasBuilding(LocalDate d, Collection<String> pnus) {
            return rows.stream().anyMatch(r -> r.pnu() != null && pnus.contains(r.pnu()));
        }

        @Override
        public List<Unit> unitsByPnu(LocalDate d, Collection<String> pnus, String hoNorm) {
            return rows.stream()
                    .filter(r -> r.pnu() != null && pnus.contains(r.pnu()))
                    .filter(r -> OfficetelNames.ho(r.spec().ho()).equals(hoNorm))
                    .map(this::toUnit)
                    .toList();
        }

        @Override
        public List<Unit> unitsByPnuFloorHo(
                LocalDate d, Collection<String> pnus, List<String[]> floorHo) {
            return rows.stream()
                    .filter(r -> r.pnu() != null && pnus.contains(r.pnu()))
                    .filter(
                            r ->
                                    floorHo.stream()
                                            .anyMatch(
                                                    p ->
                                                            p[0].equals(r.spec().floor())
                                                                    && p[1].equals(
                                                                            OfficetelNames.ho(
                                                                                    r.spec()
                                                                                            .ho()))))
                    .map(this::toUnit)
                    .toList();
        }

        @Override
        public List<Unit> unitsByName(
                LocalDate d, Collection<String> admCds, String nameNorm, String hoNorm) {
            return rows.stream()
                    .filter(r -> admCds.contains(admOf.get(r.spec().id())))
                    .filter(r -> OfficetelNames.name(r.name()).equals(nameNorm))
                    .filter(r -> OfficetelNames.ho(r.spec().ho()).equals(hoNorm))
                    .map(this::toUnit)
                    .toList();
        }

        @Override
        public Optional<Unit> unit(long id) {
            return rows.stream().filter(r -> r.spec().id() == id).map(this::toUnit).findFirst();
        }

        private Unit toUnit(Row r) {
            Spec s = r.spec();
            boolean hasDong =
                    rows.stream()
                            .filter(o -> java.util.Objects.equals(o.pnu(), r.pnu()))
                            .anyMatch(o -> !OfficetelNames.dong(o.spec().dong()).isEmpty());
            return new Unit(
                    s.id(),
                    NOTICE,
                    admOf.get(s.id()),
                    r.name(),
                    hasDong,
                    OfficetelNames.dong(s.dong()),
                    "지상층",
                    s.floor(),
                    s.ho(),
                    s.price(),
                    new BigDecimal(s.excl()),
                    s.shared() == null ? null : new BigDecimal(s.shared()));
        }
    }
}
