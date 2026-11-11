package kr.ansimzip.price.officetel;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.sql.PreparedStatement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 국세청 "상업용건물 및 오피스텔 기준시가" xlsx 를 V13 테이블에 넣는다 (API.md 8-9). {@code 상가종류코드 = 오피스텔} 행만.
 *
 * <p>같은 고시일(과 지역)의 기존 값을 지우고 한 트랜잭션으로 다시 넣는다. 도중에 실패하면 이전 값이 그대로 남는다. 로컬은 지역 하나만 ({@code region},
 * 법정동코드 앞자리), 배포 서버는 전체를 넣는다.
 */
@Component
public class OfficetelLoader {

    private static final Logger log = LoggerFactory.getLogger(OfficetelLoader.class);
    private static final String KIND = "오피스텔";
    private static final List<String> HEADER =
            List.of(
                    "상가건물번호",
                    "상가종류코드",
                    "고시일자",
                    "법정동코드",
                    "특수지코드",
                    "번지",
                    "호",
                    "상가건물블록주소",
                    "상가건물동주소",
                    "건물층구분코드",
                    "상가건물층주소",
                    "상가건물호주소",
                    "고시가격",
                    "전용면적",
                    "공유면적");
    private static final int BATCH = 5_000;

    private final JdbcTemplate jdbc;

    public OfficetelLoader(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Result(
            LocalDate noticeDate, int buildings, int units, int duplicates, int skipped) {}

    /**
     * @param region 법정동코드 앞자리(예: 강남구 "11680"). null 이면 전체
     */
    @Transactional
    public Result load(Path file, String region) {
        var state = new State(region);
        XlsxRowReader.read(file, state::accept);
        state.flush();
        if (state.noticeDate == null) {
            throw new IllegalStateException("오피스텔 행이 없어요. 파일이나 지역 코드를 확인해 주세요");
        }
        // 모든 값이 같은 행만 지운다. 층까지 같아도 값이 다른 행은 둘 다 남긴다 (API.md 6장)
        int duplicates =
                jdbc.update(
                        """
                        delete from officetel_unit a using officetel_unit b, officetel_building g
                        where a.building_id = b.building_id and a.id > b.id
                          and g.id = a.building_id and g.notice_date = ? and g.source_adm_cd like ?
                          and a.ho_norm = b.ho_norm and a.dong_norm = b.dong_norm
                          and a.dong_raw = b.dong_raw and a.floor_type = b.floor_type
                          and a.floor_raw = b.floor_raw and a.ho_raw = b.ho_raw
                          and a.price_per_m2 = b.price_per_m2 and a.exclusive_area = b.exclusive_area
                          and a.shared_area is not distinct from b.shared_area
                        """,
                        state.noticeDate,
                        state.likeRegion());
        var result =
                new Result(
                        state.noticeDate,
                        state.buildingIds.size(),
                        state.units - duplicates,
                        duplicates,
                        state.skipped);
        log.info("오피스텔 기준시가 적재 끝: {}", result);
        return result;
    }

    private final class State {
        final String region;
        final Map<Long, Long> buildingIds = new HashMap<>();
        final List<Object[]> pending = new ArrayList<>();
        LocalDate noticeDate;
        boolean headerChecked;
        int units;
        int skipped;

        State(String region) {
            this.region = region == null || region.isBlank() ? null : region.trim();
        }

        String likeRegion() {
            return (region == null ? "" : region) + "%";
        }

        void accept(String[] row) {
            if (!headerChecked) {
                // 열 순서가 바뀐 파일을 엉뚱한 칸으로 넣지 않게 머리글부터 확인한다
                for (int i = 0; i < HEADER.size(); i++) {
                    if (i >= row.length || !HEADER.get(i).equals(row[i].trim())) {
                        throw new IllegalStateException("머리글이 예상과 달라요: " + String.join(",", row));
                    }
                }
                headerChecked = true;
                return;
            }
            if (row.length < 14 || HEADER.get(0).equals(row[0].trim())) return; // 시트마다 머리글
            if (!KIND.equals(row[1].trim())) return;
            String admCd = row[3].trim();
            if (region != null && !admCd.startsWith(region)) return;

            LocalDate date = LocalDate.parse(row[2].trim(), DateTimeFormatter.BASIC_ISO_DATE);
            if (noticeDate == null) {
                noticeDate = date;
                jdbc.update(
                        "delete from officetel_building where notice_date = ? and source_adm_cd like ?",
                        noticeDate,
                        likeRegion());
            } else if (!noticeDate.equals(date)) {
                throw new IllegalStateException("고시일이 둘 이상이에요: " + noticeDate + ", " + date);
            }

            BigDecimal price = number(row[12]);
            BigDecimal exclusive = area(row[13]);
            if (price == null || exclusive == null) {
                skipped++;
                return;
            }
            long buildingId =
                    buildingIds.computeIfAbsent(sourceNo(row[0]), no -> insertBuilding(no, row));
            String dong = row[8];
            String ho = row[11];
            pending.add(
                    new Object[] {
                        buildingId,
                        dong.trim(),
                        OfficetelNames.dong(dong),
                        row[9].trim(),
                        row[10].trim(),
                        ho.trim(),
                        OfficetelNames.ho(ho),
                        price.longValueExact(),
                        exclusive,
                        row.length > 14 ? area(row[14]) : null
                    });
            units++;
            if (pending.size() >= BATCH) flush();
        }

        long insertBuilding(long sourceNo, String[] row) {
            String admCd = row[3].trim();
            String landType = row[4].trim();
            String main = row[5].trim();
            String sub = row[6].trim();
            String name = row[7].trim();
            return jdbc.queryForObject(
                    """
                    insert into officetel_building
                      (notice_date, source_no, source_adm_cd, land_type, lot_main, lot_sub, source_pnu,
                       building_name, name_norm)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?) returning id
                    """,
                    Long.class,
                    noticeDate,
                    sourceNo,
                    admCd,
                    landType,
                    main,
                    sub,
                    OfficetelNames.pnu(admCd, landType, main, sub),
                    name,
                    OfficetelNames.name(name));
        }

        void flush() {
            if (pending.isEmpty()) return;
            jdbc.batchUpdate(
                    """
                    insert into officetel_unit
                      (building_id, dong_raw, dong_norm, floor_type, floor_raw, ho_raw, ho_norm,
                       price_per_m2, exclusive_area, shared_area)
                    values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    pending,
                    pending.size(),
                    (PreparedStatement ps, Object[] v) -> {
                        for (int i = 0; i < 9; i++) ps.setObject(i + 1, v[i]);
                        if (v[9] == null) ps.setNull(10, Types.NUMERIC);
                        else ps.setBigDecimal(10, (BigDecimal) v[9]);
                    });
            pending.clear();
        }
    }

    private static long sourceNo(String raw) {
        return new BigDecimal(raw.trim()).longValueExact();
    }

    private static BigDecimal number(String raw) {
        if (raw == null || raw.isBlank()) return null;
        return new BigDecimal(raw.trim());
    }

    /** 파일 값에 "19.111000000000001" 같은 부동소수 꼬리가 있어 소수 셋째 자리로 맞춘다 */
    static BigDecimal area(String raw) {
        BigDecimal n = number(raw);
        return n == null ? null : n.setScale(3, RoundingMode.HALF_UP);
    }
}
