package kr.ansimzip.timeline.service;

import static kr.ansimzip.timeline.domain.TaskCode.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.LocalDate;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.TimelineResponse.Task;
import kr.ansimzip.timeline.service.TaskDates.Facts;
import org.junit.jupiter.api.Test;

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
        return new Facts(
                d(contract),
                d(balance),
                d(moveIn),
                d(reported),
                d(leaseEnd),
                deposit,
                rent,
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
    void moveInEffectIsNextDayMidnightAcrossMonthYearAndLeapDay() {
        assertEquals(
                "2026-11-29T00:00:00+09:00",
                task(MOVE_IN_REPORT, korean("2026-11-28", null)).effectiveAt());
        assertEquals(
                "2026-12-01T00:00:00+09:00",
                task(MOVE_IN_REPORT, korean("2026-11-30", null)).effectiveAt());
        assertEquals(
                "2027-01-01T00:00:00+09:00",
                task(MOVE_IN_REPORT, korean("2026-12-31", null)).effectiveAt());
        assertEquals(
                "2028-02-29T00:00:00+09:00",
                task(MOVE_IN_REPORT, korean("2028-02-28", null)).effectiveAt());
    }

    @Test
    void actualReportDayDrivesEffectAndRegistryRecheck() {
        var reported = korean("2026-11-28", "2026-12-02");
        assertEquals("2026-12-03T00:00:00+09:00", task(MOVE_IN_REPORT, reported).effectiveAt());
        assertEquals("2026-12-03", task(REGISTRY_AFTER_MOVE_IN, reported).dueDate());
        assertEquals("2026-12-03", task(DEPOSIT_GUARANTEE, reported).dueDate());
        // 신고일을 지우면 잔금일 다음 날로 돌아간다.
        var cleared = korean("2026-11-28", null);
        assertEquals("2026-11-29", task(REGISTRY_AFTER_MOVE_IN, cleared).dueDate());
        assertEquals("2026-11-29", task(DEPOSIT_GUARANTEE, cleared).dueDate());
        assertNull(task(REGISTRY_AFTER_MOVE_IN, cleared).effectiveAt());
        assertNull(task(LEASE_REPORT, cleared).effectiveAt());
    }

    @Test
    void entryFallsBackToBalanceAndMissingDatesStayNull() {
        var noMoveIn = korean("2026-11-28", null);
        assertEquals("2026-11-28", task(MOVE_IN_REPORT, noMoveIn).dueDate());
        assertEquals(1L, task(MOVE_IN_REPORT, noMoveIn).dDay());
        assertEquals("2026-12-12", task(MOVE_IN_REPORT, noMoveIn).deadline());
        var moveIn =
                facts(
                        "2026-11-03",
                        "2026-11-28",
                        "2026-12-05",
                        null,
                        null,
                        100_000_000L,
                        null,
                        false);
        assertEquals("2026-12-19", task(MOVE_IN_REPORT, moveIn).deadline());
        assertEquals("2026-12-03", task(LEASE_REPORT, moveIn).deadline());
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
    void foreignerUsesResidenceChangeWithFifteenDays() {
        var f = facts("2026-11-03", "2026-11-28", null, null, null, 1L, null, true);
        var residence = task(RESIDENCE_CHANGE_REPORT, f);
        assertTrue(residence.isApplicable());
        assertEquals("2026-12-13", residence.deadline());
        assertEquals("2026-11-29T00:00:00+09:00", residence.effectiveAt());
        var moveIn = task(MOVE_IN_REPORT, f);
        assertFalse(moveIn.isApplicable());
        assertEquals(TaskStatus.SKIPPED, moveIn.status());
        assertNull(moveIn.dueDate());
        assertNull(moveIn.effectiveAt());
        var korean = task(RESIDENCE_CHANGE_REPORT, korean("2026-11-28", null));
        assertFalse(korean.isApplicable());
        assertEquals(TaskStatus.SKIPPED, korean.status());
    }

    @Test
    void leaseReportTargetUsesStrictlyGreaterThresholds() {
        assertFalse(lease(60_000_000L, null));
        assertTrue(lease(60_000_001L, null));
        assertFalse(lease(10_000_000L, 300_000L));
        assertTrue(lease(10_000_000L, 300_001L));
        assertTrue(lease(70_000_000L, 0L));
        assertTrue(lease(null, null));
        assertTrue(lease(null, 0L));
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
    void guaranteeDeadlineIsHalfOfLeaseTerm() {
        assertEquals(
                "2026-01-11",
                TaskDates.deadline(
                                DEPOSIT_GUARANTEE,
                                facts(
                                        "2026-01-01",
                                        null,
                                        null,
                                        null,
                                        "2026-01-21",
                                        1L,
                                        null,
                                        false))
                        .toString());
        assertEquals(
                "2026-01-11",
                TaskDates.deadline(
                                DEPOSIT_GUARANTEE,
                                facts(
                                        "2026-01-01",
                                        null,
                                        null,
                                        null,
                                        "2026-01-22",
                                        1L,
                                        null,
                                        false))
                        .toString());
        assertNull(
                TaskDates.deadline(
                        DEPOSIT_GUARANTEE,
                        facts("2026-01-01", null, null, null, null, 1L, null, false)));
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
