package kr.ansimzip.timeline.service;

import static kr.ansimzip.timeline.domain.TaskCode.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.TimelineResponse.Task;
import kr.ansimzip.timeline.service.TaskDates.Facts;
import org.junit.jupiter.api.Test;

/** 법정기한_타임라인_API.md "필수 단위 테스트" 1·3~8·11번. 2·9·10번은 TimelineDatesTest. */
class TaskDatesTest {
    static LocalDate d(String value) {
        return value == null ? null : LocalDate.parse(value);
    }

    static Facts facts(
            String contract,
            String balance,
            String moveIn,
            String reported,
            String leaseEnd,
            Long deposit,
            Long rent,
            boolean foreigner) {
        return facts(
                contract, balance, moveIn, reported, leaseEnd, deposit, rent, null, null,
                foreigner);
    }

    static Facts facts(
            String contract,
            String balance,
            String moveIn,
            String reported,
            String leaseEnd,
            Long deposit,
            Long rent,
            String leaseType,
            String roadAddress,
            boolean foreigner) {
        return new Facts(
                d(contract),
                d(balance),
                d(moveIn),
                d(reported),
                d(leaseEnd),
                deposit,
                rent,
                leaseType,
                roadAddress,
                foreigner);
    }

    static Facts korean(String balance, String reported) {
        return facts(
                "2026-11-03", balance, null, reported, "2028-11-27", 150_000_000L, null, false);
    }

    static Task task(TaskCode code, Facts f) {
        return TaskDates.task(code, 1, TaskStatus.TODO, f, d("2026-11-27"));
    }

    @Test
    void effectIsNextDayMidnightOnlyAfterActualReport() {
        assertEquals(
                "2026-11-29T00:00:00+09:00",
                task(MOVE_IN_REPORT, korean("2026-11-28", "2026-11-28")).effectiveAt());
        assertEquals(
                "2026-12-01T00:00:00+09:00",
                task(MOVE_IN_REPORT, korean("2026-11-28", "2026-11-30")).effectiveAt());
        assertEquals(
                "2027-01-01T00:00:00+09:00",
                task(MOVE_IN_REPORT, korean("2026-11-28", "2026-12-31")).effectiveAt());
        assertEquals(
                "2028-02-29T00:00:00+09:00",
                task(MOVE_IN_REPORT, korean("2028-02-20", "2028-02-28")).effectiveAt());
        // 신고 전(TODO, 잔금일만 있음)에는 예정일로 효력 시각을 만들지 않는다.
        var todo = task(MOVE_IN_REPORT, korean("2026-11-28", null));
        assertEquals("2026-11-28", todo.dueDate());
        assertNull(todo.effectiveAt());
        assertNull(task(REGISTRY_AFTER_MOVE_IN, korean("2026-11-28", "2026-11-28")).effectiveAt());
        assertNull(task(LEASE_REPORT, korean("2026-11-28", "2026-11-28")).effectiveAt());
    }

    @Test
    void entryFallsBackToBalanceAndLateMoveInDelaysReport() {
        var noMoveIn = korean("2026-11-28", null);
        assertEquals("2026-11-28", task(MOVE_IN_REPORT, noMoveIn).dueDate());
        assertEquals(1L, task(MOVE_IN_REPORT, noMoveIn).dDay());
        assertEquals("2026-12-12", task(MOVE_IN_REPORT, noMoveIn).deadline());
        // 잔금 11-28 뒤 12-05 입주: 입주 전에 신고·재확인을 안내하지 않는다.
        var late =
                facts(
                        "2026-11-03",
                        "2026-11-28",
                        "2026-12-05",
                        null,
                        null,
                        100_000_000L,
                        null,
                        false);
        assertEquals("2026-12-05", task(MOVE_IN_REPORT, late).dueDate());
        assertEquals("2026-12-19", task(MOVE_IN_REPORT, late).deadline());
        var none = facts(null, null, null, null, null, null, null, false);
        for (var code : TimelineService.AFTER) {
            var value = task(code, none);
            assertNull(value.dueDate(), code.name());
            assertNull(value.dDay(), code.name());
            assertNull(value.deadline(), code.name());
            assertNull(value.effectiveAt(), code.name());
        }
        assertNull(task(LANDLORD_TAX, none).dueDate());
        assertEquals("2026-11-03", task(LANDLORD_TAX, noMoveIn).dueDate());
    }

    @Test
    void registryBeforeBalanceFollowsBalanceDateForBothCitizensAndForeigners() {
        var kr = korean("2026-11-28", null);
        var krTask = task(REGISTRY_BEFORE_BALANCE, kr);
        assertTrue(krTask.isApplicable());
        assertEquals("2026-11-28", krTask.dueDate());
        assertEquals(1L, krTask.dDay());
        assertNull(krTask.deadline());
        assertNull(krTask.effectiveAt());

        var vn = facts("2026-11-03", "2026-12-10", null, null, null, 1L, null, true);
        var vnTask = task(REGISTRY_BEFORE_BALANCE, vn);
        assertTrue(vnTask.isApplicable());
        assertEquals("2026-12-10", vnTask.dueDate());
        assertEquals(13L, vnTask.dDay());
        assertNull(vnTask.deadline());
        assertNull(vnTask.effectiveAt());

        var noBalance = facts("2026-11-03", null, null, null, null, 1L, null, false);
        var noBalanceTask = task(REGISTRY_BEFORE_BALANCE, noBalance);
        assertTrue(noBalanceTask.isApplicable());
        assertNull(noBalanceTask.dueDate());
        assertNull(noBalanceTask.dDay());
    }

    @Test
    void registryRecheckFollowsReportThenEntry() {
        var reported = korean("2026-11-28", "2026-12-02");
        assertEquals("2026-12-03", task(REGISTRY_AFTER_MOVE_IN, reported).dueDate());
        assertEquals("2026-12-03", task(DEPOSIT_GUARANTEE, reported).dueDate());
        var cleared = korean("2026-11-28", null);
        assertEquals("2026-11-29", task(REGISTRY_AFTER_MOVE_IN, cleared).dueDate());
        assertEquals("2026-11-29", task(DEPOSIT_GUARANTEE, cleared).dueDate());
        var late = facts("2026-11-03", "2026-11-28", "2026-12-05", null, null, 1L, null, false);
        assertEquals("2026-12-06", task(REGISTRY_AFTER_MOVE_IN, late).dueDate());
    }

    @Test
    void foreignerReportDateDrivesEffectAndRecheck() {
        var f = facts("2026-11-03", "2026-11-28", null, "2026-12-05", null, 1L, null, true);
        var residence = task(RESIDENCE_CHANGE_REPORT, f);
        assertTrue(residence.isApplicable());
        assertEquals("2026-11-28", residence.dueDate());
        assertEquals("2026-12-13", residence.deadline());
        assertEquals("2026-12-06T00:00:00+09:00", residence.effectiveAt());
        assertEquals("2026-12-06", task(REGISTRY_AFTER_MOVE_IN, f).dueDate());
        var moveIn = task(MOVE_IN_REPORT, f);
        assertFalse(moveIn.isApplicable());
        assertEquals(TaskStatus.SKIPPED, moveIn.status());
        assertNull(moveIn.dueDate());
        assertNull(moveIn.effectiveAt());
        var notYet = facts("2026-11-03", "2026-11-28", null, null, null, 1L, null, true);
        assertNull(task(RESIDENCE_CHANGE_REPORT, notYet).effectiveAt());
        var korean = task(RESIDENCE_CHANGE_REPORT, korean("2026-11-28", null));
        assertFalse(korean.isApplicable());
        assertEquals(TaskStatus.SKIPPED, korean.status());
    }

    @Test
    void leaseReportAmountUsesStrictlyGreaterThresholds() {
        assertFalse(lease(60_000_000L, null));
        assertTrue(lease(60_000_001L, null));
        assertFalse(lease(10_000_000L, 300_000L));
        assertTrue(lease(10_000_000L, 300_001L));
        assertTrue(lease(70_000_000L, 0L));
        assertTrue(lease(null, null));
        assertTrue(lease(null, 0L));
        // 전세로 바뀐 뒤 남은 월세는 판정에 쓰지 않는다.
        assertFalse(
                task(
                                LEASE_REPORT,
                                facts(
                                        "2026-11-03",
                                        "2026-11-28",
                                        null,
                                        null,
                                        null,
                                        30_000_000L,
                                        500_000L,
                                        "JEONSE",
                                        null,
                                        false))
                        .isApplicable());
        var skipped =
                TaskDates.task(
                        LEASE_REPORT,
                        2,
                        TaskStatus.DONE,
                        facts("2026-11-03", "2026-11-28", null, null, null, 1L, 1L, false),
                        d("2026-11-27"));
        assertEquals(TaskStatus.SKIPPED, skipped.status());
        assertNull(skipped.deadline());
    }

    static boolean lease(Long deposit, Long rent) {
        return task(
                        LEASE_REPORT,
                        facts("2026-11-03", "2026-11-28", null, null, null, deposit, rent, false))
                .isApplicable();
    }

    @Test
    void leaseReportRegionExcludesProvinceCounties() {
        assertFalse(TaskDates.leaseRegionCovered("충청남도 예산군 예산읍 천변로 1"));
        assertFalse(TaskDates.leaseRegionCovered("강원특별자치도 홍천군 홍천읍 1"));
        assertTrue(TaskDates.leaseRegionCovered("부산광역시 기장군 기장읍 1"));
        assertTrue(TaskDates.leaseRegionCovered("경기도 양평군 양평읍 1"));
        assertTrue(TaskDates.leaseRegionCovered("충청남도 천안시 동남구 1"));
        assertTrue(TaskDates.leaseRegionCovered("세종특별자치시 한누리대로 1"));
        assertTrue(TaskDates.leaseRegionCovered(null));
        // 금액은 대상이어도 지역이 아니면 비대상이다.
        assertFalse(
                task(
                                LEASE_REPORT,
                                facts(
                                        "2026-11-03",
                                        "2026-11-28",
                                        null,
                                        null,
                                        null,
                                        100_000_000L,
                                        null,
                                        "JEONSE",
                                        "충청남도 예산군 예산읍 천변로 1",
                                        false))
                        .isApplicable());
    }

    @Test
    void leaseReportDueIsEarlierOfBalanceAndDeadline() {
        assertEquals("2026-12-01", leaseDue("2026-11-01", "2026-12-20"));
        assertEquals("2026-11-20", leaseDue("2026-11-01", "2026-11-20"));
        assertEquals("2026-11-20", leaseDue(null, "2026-11-20"));
        assertEquals("2026-12-01", leaseDue("2026-11-01", null));
    }

    static String leaseDue(String contract, String balance) {
        return task(
                        LEASE_REPORT,
                        facts(contract, balance, null, null, null, 100_000_000L, null, false))
                .dueDate();
    }

    @Test
    void guaranteeDeadlineIsHalfOfLeaseTerm() {
        assertEquals("2026-01-11", guarantee("2026-01-01", "2026-01-21"));
        assertEquals("2026-01-11", guarantee("2026-01-01", "2026-01-22"));
        assertNull(guarantee("2026-01-01", null));
        // 시작일이 종료일 뒤로 간 경우 뒤집힌 기간으로 기한을 만들지 않는다.
        assertNull(guarantee("2026-02-01", "2026-01-21"));
        assertNull(guarantee("2026-01-21", "2026-01-21"));
    }

    @Test
    void guaranteeDeadlineStartsAtBalanceNotContractOrReport() {
        // 계약일이 달라도, 신고가 늦어도 계약기간의 절반은 그대로다.
        var early = facts("2026-01-01", "2026-03-01", null, null, "2028-03-01", 1L, null, false);
        var late =
                facts(
                        "2026-02-20",
                        "2026-03-01",
                        null,
                        "2026-04-10",
                        "2028-03-01",
                        1L,
                        null,
                        false);
        assertEquals("2027-03-01", TaskDates.deadline(DEPOSIT_GUARANTEE, early).toString());
        assertEquals("2027-03-01", TaskDates.deadline(DEPOSIT_GUARANTEE, late).toString());
        // 잔금일이 없으면 다른 날짜로 대신 채우지 않는다.
        assertNull(
                TaskDates.deadline(
                        DEPOSIT_GUARANTEE,
                        facts("2026-01-01", null, null, null, "2028-03-01", 1L, null, false)));
    }

    static String guarantee(String balance, String leaseEnd) {
        var day =
                TaskDates.deadline(
                        DEPOSIT_GUARANTEE,
                        facts(null, balance, null, null, leaseEnd, 1L, null, false));
        return day == null ? null : day.toString();
    }

    @Test
    void storedStatusIsKeptForApplicableTasks() {
        var value =
                TaskDates.task(
                        MOVE_IN_REPORT,
                        1,
                        TaskStatus.DONE,
                        korean("2026-11-28", null),
                        d("2026-11-30"));
        assertEquals(TaskStatus.DONE, value.status());
        assertEquals(-2L, value.dDay());
    }
}
