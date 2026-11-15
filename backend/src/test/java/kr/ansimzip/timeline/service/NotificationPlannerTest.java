package kr.ansimzip.timeline.service;

import static kr.ansimzip.timeline.domain.TaskCode.*;
import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import java.util.List;
import kr.ansimzip.timeline.service.NotificationPlanner.Due;
import kr.ansimzip.timeline.service.NotificationPlanner.Message;
import kr.ansimzip.timeline.service.NotificationPlanner.Slot;
import org.junit.jupiter.api.Test;

class NotificationPlannerTest {
    static Instant kst(String local) {
        return LocalDateTime.parse(local).atZone(ZoneId.of("Asia/Seoul")).toInstant();
    }

    static Due due(kr.ansimzip.timeline.domain.TaskCode code, String phase, int order, String day) {
        return new Due(code, phase, order, LocalDate.parse(day));
    }

    static Message message(Slot slot) {
        return NotificationPlanner.message(slot.slotAt(), slot.tasks());
    }

    @Test
    void eveAndDaySlotsOpenForTwoHoursInKst() {
        var tasks = List.of(due(LEASE_REPORT, "AFTER", 2, "2026-11-28"));
        assertTrue(NotificationPlanner.plan(tasks, kst("2026-11-27T19:59:59")).isEmpty());
        var eve = NotificationPlanner.plan(tasks, kst("2026-11-27T20:00:00"));
        assertEquals(1, eve.size());
        assertEquals(OffsetDateTime.parse("2026-11-27T20:00+09:00"), eve.getFirst().slotAt());
        assertEquals(kst("2026-11-27T22:00:00"), eve.getFirst().windowEnd());
        assertEquals("내일 할 일 1개", message(eve.getFirst()).title());
        assertEquals(1, NotificationPlanner.plan(tasks, kst("2026-11-27T21:59:59")).size());
        assertTrue(NotificationPlanner.plan(tasks, kst("2026-11-27T22:00:00")).isEmpty());
        var day = NotificationPlanner.plan(tasks, kst("2026-11-28T08:00:00"));
        assertEquals("오늘 할 일 1개", message(day.getFirst()).title());
        // 서버가 3시간 멈췄다가 11시에 깨어나면 지난 알림은 건너뛴다.
        assertTrue(NotificationPlanner.plan(tasks, kst("2026-11-28T11:00:00")).isEmpty());
        // UTC 기준(전날 23:00Z = 08:00 KST)으로 잘못 계산하지 않는다.
        assertEquals(
                OffsetDateTime.parse("2026-11-28T08:00+09:00"),
                NotificationPlanner.plan(tasks, Instant.parse("2026-11-27T23:00:00Z"))
                        .getFirst()
                        .slotAt());
    }

    @Test
    void sameSlotTasksAreOneNotificationInPhaseOrderWithNextDayEffect() {
        var slots =
                NotificationPlanner.plan(
                        List.of(
                                due(REGISTRY_AFTER_MOVE_IN, "AFTER", 3, "2026-11-29"),
                                due(LEASE_REPORT, "AFTER", 2, "2026-11-28"),
                                due(MOVE_IN_REPORT, "AFTER", 1, "2026-11-28"),
                                due(STANDARD_CLAUSE, "DURING", 5, "2026-11-28")),
                        kst("2026-11-28T08:30:00"));
        assertEquals(1, slots.size());
        var slot = slots.getFirst();
        assertEquals(List.of(STANDARD_CLAUSE, MOVE_IN_REPORT, LEASE_REPORT), slot.codes());
        var message = message(slot);
        assertEquals("오늘 할 일 3개", message.title());
        assertEquals("표준 특약 대조 외 2개 · 효력은 신고 다음 날 0시부터", message.body());
        assertEquals("/timeline?phase=DURING", message.url());
    }

    @Test
    void contractDayMixesBeforeAndDuringAndBeforeLeads() {
        var tasks =
                List.of(
                        due(LANDLORD_IDENTITY, "DURING", 1, "2026-11-03"),
                        due(DEFAULTER_LIST, "BEFORE", 4, "2026-11-03"),
                        due(REGISTRY_BEFORE_CONTRACT, "BEFORE", 1, "2026-11-03"));
        var slot = NotificationPlanner.plan(tasks, kst("2026-11-02T20:10:00")).getFirst();
        var message = message(slot);
        assertEquals("내일 할 일 3개", message.title());
        assertEquals("등기부 올려서 주소·빚 확인 외 2개", message.body());
        assertEquals("/timeline?phase=BEFORE", message.url());
    }

    @Test
    void singleTaskHasNoOthersCountAndEveryCodeHasName() {
        var slot =
                NotificationPlanner.plan(
                                List.of(due(DEPOSIT_GUARANTEE, "AFTER", 4, "2026-12-01")),
                                kst("2026-11-30T20:30:00"))
                        .getFirst();
        assertEquals("반환보증 가입", message(slot).body());
        assertFalse(message(slot).body().contains("외 0개"));
        assertEquals("/timeline?phase=AFTER", message(slot).url());
        var residence =
                NotificationPlanner.plan(
                                List.of(due(RESIDENCE_CHANGE_REPORT, "AFTER", 5, "2026-12-01")),
                                kst("2026-12-01T08:00:00"))
                        .getFirst();
        assertTrue(message(residence).body().endsWith("효력은 신고 다음 날 0시부터"));
        for (var code : kr.ansimzip.timeline.domain.TaskCode.values())
            assertNotNull(NotificationPlanner.NAMES.get(code), code.name());
    }

    @Test
    void backoffDoublesUpToThirtyMinutesAndStaysWithinEightTriesInTwoHours() {
        assertEquals(Duration.ofMinutes(1), NotificationService.backoff(1));
        assertEquals(Duration.ofMinutes(16), NotificationService.backoff(5));
        assertEquals(Duration.ofMinutes(30), NotificationService.backoff(9));
        Duration elapsed = Duration.ZERO;
        int tries = 1;
        while (true) {
            elapsed = elapsed.plus(NotificationService.backoff(tries));
            if (elapsed.compareTo(Duration.ofHours(2)) >= 0) break;
            tries++;
        }
        assertTrue(tries <= 8, "tries=" + tries);
    }
}
