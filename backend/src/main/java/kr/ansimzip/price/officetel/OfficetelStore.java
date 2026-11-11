package kr.ansimzip.price.officetel;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** 적재한 오피스텔 기준시가 읽기. 조회 규칙(OfficetelLookup)을 DB 없이 시험하려고 나눴다 */
public interface OfficetelStore {

    /** 가장 최근 고시일. 아무것도 적재하지 않았으면 비어 있다 */
    Optional<LocalDate> latestNoticeDate();

    /** 지번(source_pnu)이 맞는 건물이 하나라도 있는지 */
    boolean hasBuilding(LocalDate noticeDate, Collection<String> pnus);

    /** 지번이 맞는 건물들에서 호가 같은 행 */
    List<Unit> unitsByPnu(LocalDate noticeDate, Collection<String> pnus, String hoNorm);

    /**
     * 호 칸에 층을 빼고 적은 건물(8층 "13" = 813호)용. 지상층에서 (층, 호) 쌍이 맞는 행. 정확히 같은 호가 없을 때만 쓴다
     *
     * @param floorHo [층(앞 0 없음), ho_norm] 쌍들
     */
    List<Unit> unitsByPnuFloorHo(
            LocalDate noticeDate, Collection<String> pnus, List<String[]> floorHo);

    /** 법정동코드 안에서 건물명이 같은 건물들의 호가 같은 행 (지번으로 못 찾았을 때만) */
    List<Unit> unitsByName(
            LocalDate noticeDate, Collection<String> admCds, String nameNorm, String hoNorm);

    Optional<Unit> unit(long id);

    /**
     * @param buildingHasDong 그 건물에 동 이름이 있는 행이 하나라도 있는지. 없으면 호만으로 찾는다
     */
    record Unit(
            long id,
            LocalDate noticeDate,
            String sourceAdmCd,
            String buildingName,
            boolean buildingHasDong,
            String dongNorm,
            String floorType,
            String floorRaw,
            String hoRaw,
            long pricePerM2,
            BigDecimal exclusiveArea,
            BigDecimal sharedArea) {}
}
