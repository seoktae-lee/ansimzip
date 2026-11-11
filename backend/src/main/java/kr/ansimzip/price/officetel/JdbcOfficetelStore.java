package kr.ansimzip.price.officetel;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcOfficetelStore implements OfficetelStore {

    private static final String SELECT =
            """
            select u.id, g.notice_date, g.source_adm_cd, g.building_name,
                   exists(select 1 from officetel_unit d where d.building_id = g.id and d.dong_norm <> '')
                     as building_has_dong,
                   u.dong_norm, u.floor_type, u.floor_raw, u.ho_raw, u.price_per_m2,
                   u.exclusive_area, u.shared_area
            from officetel_unit u join officetel_building g on g.id = u.building_id
            """;

    private final JdbcTemplate jdbc;

    public JdbcOfficetelStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<LocalDate> latestNoticeDate() {
        return Optional.ofNullable(
                jdbc.queryForObject(
                        "select max(notice_date) from officetel_building", LocalDate.class));
    }

    @Override
    public boolean hasBuilding(LocalDate noticeDate, Collection<String> pnus) {
        return Boolean.TRUE.equals(
                jdbc.query(
                        con -> {
                            var ps =
                                    con.prepareStatement(
                                            "select exists(select 1 from officetel_building"
                                                    + " where notice_date = ? and source_pnu = any(?))");
                            ps.setObject(1, noticeDate);
                            ps.setArray(2, array(con, pnus));
                            return ps;
                        },
                        rs -> rs.next() && rs.getBoolean(1)));
    }

    @Override
    public List<Unit> unitsByPnu(LocalDate noticeDate, Collection<String> pnus, String hoNorm) {
        return jdbc.query(
                con -> {
                    var ps =
                            con.prepareStatement(
                                    SELECT
                                            + " where g.notice_date = ? and g.source_pnu = any(?)"
                                            + " and u.ho_norm = ? order by u.id");
                    ps.setObject(1, noticeDate);
                    ps.setArray(2, array(con, pnus));
                    ps.setString(3, hoNorm);
                    return ps;
                },
                JdbcOfficetelStore::unit);
    }

    @Override
    public List<Unit> unitsByPnuFloorHo(
            LocalDate noticeDate, Collection<String> pnus, List<String[]> floorHo) {
        if (floorHo.isEmpty()) return List.of();
        return jdbc.query(
                con -> {
                    var ps =
                            con.prepareStatement(
                                    SELECT
                                            + " join unnest(?::varchar[], ?::varchar[]) as p(f, h)"
                                            + " on ltrim(u.floor_raw, '0') = p.f and u.ho_norm = p.h"
                                            + " where g.notice_date = ? and g.source_pnu = any(?)"
                                            + " and u.floor_type = '지상층' order by u.id");
                    ps.setArray(1, array(con, floorHo.stream().map(p -> p[0]).toList()));
                    ps.setArray(2, array(con, floorHo.stream().map(p -> p[1]).toList()));
                    ps.setObject(3, noticeDate);
                    ps.setArray(4, array(con, pnus));
                    return ps;
                },
                JdbcOfficetelStore::unit);
    }

    @Override
    public List<Unit> unitsByName(
            LocalDate noticeDate, Collection<String> admCds, String nameNorm, String hoNorm) {
        return jdbc.query(
                con -> {
                    var ps =
                            con.prepareStatement(
                                    SELECT
                                            + " where g.notice_date = ? and g.source_adm_cd = any(?)"
                                            + " and g.name_norm = ? and u.ho_norm = ? order by u.id");
                    ps.setObject(1, noticeDate);
                    ps.setArray(2, array(con, admCds));
                    ps.setString(3, nameNorm);
                    ps.setString(4, hoNorm);
                    return ps;
                },
                JdbcOfficetelStore::unit);
    }

    @Override
    public Optional<Unit> unit(long id) {
        return jdbc.query(SELECT + " where u.id = ?", JdbcOfficetelStore::unit, id).stream()
                .findFirst();
    }

    private static Array array(java.sql.Connection con, Collection<String> values)
            throws SQLException {
        return con.createArrayOf("varchar", values.toArray());
    }

    private static Unit unit(ResultSet rs, int row) throws SQLException {
        return new Unit(
                rs.getLong("id"),
                rs.getObject("notice_date", LocalDate.class),
                rs.getString("source_adm_cd"),
                rs.getString("building_name"),
                rs.getBoolean("building_has_dong"),
                rs.getString("dong_norm"),
                rs.getString("floor_type"),
                rs.getString("floor_raw"),
                rs.getString("ho_raw"),
                rs.getLong("price_per_m2"),
                rs.getBigDecimal("exclusive_area"),
                rs.getBigDecimal("shared_area"));
    }
}
