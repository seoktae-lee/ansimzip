package kr.ansimzip.timeline;

import static org.junit.jupiter.api.Assertions.*;

import java.time.*;
import java.util.*;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest
@Import(TimelineStorageTest.TimeConfig.class)
class TimelineStorageTest {
    @TestConfiguration
    static class TimeConfig {
        @Bean
        @Primary
        Clock timelineClock() {
            return Clock.fixed(Instant.parse("2026-10-31T15:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired TimelineService timeline;
    @Autowired ManualScheduleService schedules;
    @Autowired TaskStatusService statuses;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    final List<Long> ids = new ArrayList<>();

    long user() {
        long id =
                users.saveAndFlush(
                                User.dev(
                                        "read-" + UUID.randomUUID().toString().substring(0, 8),
                                        OffsetDateTime.now()))
                        .getId();
        ids.add(id);
        return id;
    }

    @AfterEach
    void cleanup() {
        for (long id : ids) users.deleteById(id);
    }

    @Test
    void savedStatusesAreReadWithoutContractAndSkippedIsNotDone() {
        long a = user(), b = user();
        statuses.put(a, TaskCode.LANDLORD_IDENTITY, new TaskStatusRequest(TaskStatus.DONE, null));
        statuses.put(a, TaskCode.PROXY_CHECK, new TaskStatusRequest(TaskStatus.SKIPPED, null));
        var value = timeline.during(a);
        assertEquals(1, value.doneCount());
        assertEquals(5, value.totalCount());
        assertEquals(TaskCode.AGENT_LICENSE, value.nextTask().taskCode());
        assertNull(value.contract().date());
        assertEquals("BEFORE", value.currentPhase());
        assertEquals(0, timeline.during(b).doneCount());
        assertEquals(0, timeline.during(null).doneCount());
        for (var code : TimelineService.DURING)
            statuses.put(a, code, new TaskStatusRequest(TaskStatus.SKIPPED, null));
        assertNull(timeline.during(a).nextTask());
        assertEquals(0, timeline.during(a).doneCount());
        for (var code : TimelineService.DURING)
            statuses.put(a, code, new TaskStatusRequest(TaskStatus.DONE, null));
        assertEquals(5, timeline.during(a).doneCount());
    }

    @Test
    void datesAndAllSourcesUsePeriodFilterWithoutMutatingSnapshot() {
        long id = user();
        var saved =
                schedules.put(
                        id,
                        new ManualScheduleRequest(
                                0L,
                                "2026-11-01",
                                "14:00",
                                "2026-11-20",
                                "2026-11-20",
                                null,
                                List.of(
                                        new ManualScheduleRequest.Extra(
                                                "pre",
                                                ManualScheduleRequest.Kind.CUSTOM,
                                                "before",
                                                "2026-10-31",
                                                null),
                                        new ManualScheduleRequest.Extra(
                                                "date",
                                                ManualScheduleRequest.Kind.CUSTOM,
                                                "same date",
                                                "2026-11-01",
                                                null),
                                        new ManualScheduleRequest.Extra(
                                                "end",
                                                ManualScheduleRequest.Kind.CUSTOM,
                                                "after",
                                                "2026-11-20",
                                                null))));
        jdbc.update(
                "insert into timeline_event(user_id,event_type,source,title,date,time) values(?,'OTHER','EXTRACTED','extracted','2026-11-01','15:00')",
                id);
        var value = timeline.during(id);
        assertEquals(
                "14:00:00",
                jdbc.queryForObject(
                        "select down_payment_time::text from contract where user_id=?",
                        String.class,
                        id));
        assertEquals(
                "14:00",
                value.events().stream()
                        .filter(e -> e.id().equals("CONTRACT:DOWN_PAYMENT"))
                        .findFirst()
                        .orElseThrow()
                        .time());
        assertEquals(
                "15:00",
                value.events().stream()
                        .filter(e -> "EXTRACTED".equals(e.source()))
                        .findFirst()
                        .orElseThrow()
                        .time());
        assertEquals("DURING", value.currentPhase());
        assertEquals(0, value.contract().dDay());
        assertEquals(19, value.balance().dDay());
        assertEquals(
                List.of("same date", "CONTRACT:DOWN_PAYMENT", "extracted"),
                value.events().stream().map(e -> e.title() == null ? e.id() : e.title()).toList());
        assertEquals("EXTRACTED", value.events().getLast().source());
        assertEquals(saved, schedules.get(id));
        jdbc.update("update contract set contract_date=null,balance_date=null where user_id=?", id);
        assertEquals(6, timeline.during(id).events().size());
        assertTrue(
                timeline.during(id).events().stream()
                        .anyMatch(e -> e.flag() != null && e.flag().code().equals("PAST_DATE")));
    }

    @Test
    void revertedReportKeepsDateButIsNotCounted() {
        long id = user();
        schedules.put(
                id,
                new kr.ansimzip.timeline.dto.ManualScheduleRequest(
                        0L, "2026-10-01", null, "2026-10-20", null, null, List.of()));
        var before = timeline.read(id, "AFTER", null).tasks();
        assertEquals("2026-10-21", task(before, TaskCode.REGISTRY_AFTER_MOVE_IN).dueDate());

        statuses.put(
                id,
                TaskCode.MOVE_IN_REPORT,
                new kr.ansimzip.timeline.dto.TaskStatusRequest(TaskStatus.DONE, "2026-10-25"));
        var done = timeline.read(id, "AFTER", null).tasks();
        assertEquals(
                "2026-10-26T00:00:00+09:00", task(done, TaskCode.MOVE_IN_REPORT).effectiveAt());
        assertEquals("2026-10-26", task(done, TaskCode.REGISTRY_AFTER_MOVE_IN).dueDate());

        // 실수로 완료했다가 되돌리면 신고 안 한 사람에게 효력 시각을 보여 주지 않는다. 날짜 칸은 남긴다.
        statuses.put(
                id,
                TaskCode.MOVE_IN_REPORT,
                new kr.ansimzip.timeline.dto.TaskStatusRequest(TaskStatus.TODO, null));
        var reverted = timeline.read(id, "AFTER", null).tasks();
        assertNull(task(reverted, TaskCode.MOVE_IN_REPORT).effectiveAt());
        assertEquals("2026-10-21", task(reverted, TaskCode.REGISTRY_AFTER_MOVE_IN).dueDate());
        assertEquals(
                java.time.LocalDate.parse("2026-10-25"),
                jdbc.queryForObject(
                        "select move_in_report_date from contract where user_id=?",
                        java.time.LocalDate.class,
                        id));

        // 다시 완료하면 날짜를 또 안 보내도 저장된 날로 돌아온다.
        statuses.put(
                id,
                TaskCode.MOVE_IN_REPORT,
                new kr.ansimzip.timeline.dto.TaskStatusRequest(TaskStatus.DONE, null));
        assertEquals(
                "2026-10-26T00:00:00+09:00",
                task(timeline.read(id, "AFTER", null).tasks(), TaskCode.MOVE_IN_REPORT)
                        .effectiveAt());
    }

    private static kr.ansimzip.timeline.dto.TimelineResponse.Task task(
            List<kr.ansimzip.timeline.dto.TimelineResponse.Task> tasks, TaskCode code) {
        return tasks.stream().filter(t -> t.taskCode() == code).findFirst().orElseThrow();
    }
}
