package kr.ansimzip.timeline;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doThrow;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.common.error.*;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.repository.TaskStatusRepository;
import kr.ansimzip.timeline.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
@Import(TaskStatusStorageTest.TimeConfig.class)
class TaskStatusStorageTest {
    @TestConfiguration
    static class TimeConfig {
        @Bean
        @Primary
        Clock taskTestClock() {
            return Clock.fixed(Instant.parse("2026-10-31T15:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired TaskStatusService service;
    @Autowired ManualScheduleService schedules;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean TaskStatusRepository statuses;
    final List<Long> ids = new ArrayList<>();

    long user() {
        long id =
                users.saveAndFlush(
                                User.dev(
                                        "task-" + UUID.randomUUID().toString().substring(0, 8),
                                        OffsetDateTime.now()))
                        .getId();
        ids.add(id);
        return id;
    }

    @AfterEach
    void cleanup() {
        for (long id : ids) users.deleteById(id);
    }

    TaskStatusResponse put(long id, TaskCode code, TaskStatus status, String day) {
        return service.put(id, code, new TaskStatusRequest(status, day));
    }

    ManualScheduleRequest snapshot(long rev) {
        return new ManualScheduleRequest(
                rev, "2026-11-01", null, "2026-11-20", null, null, List.of());
    }

    @Test
    void persistsEveryCodeAndStatusForSessionOwnerOnly() {
        long a = user(), b = user();
        for (TaskCode code : TaskCode.values()) {
            for (TaskStatus status : TaskStatus.values()) {
                var saved = put(a, code, status, null);
                assertEquals(status, statuses.find(a, code).orElseThrow().status());
                assertEquals(OffsetDateTime.parse("2026-11-01T00:00:00+09:00"), saved.updatedAt());
            }
            assertTrue(statuses.find(b, code).isEmpty());
        }
        assertEquals(0, schedules.get(a).revision());
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from contract where user_id=?", Integer.class, a));
    }

    @Test
    void retryKeepsTimestampAndDoesNotIncrementContractRevision() {
        long id = user();
        put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.DONE, "2026-11-01");
        jdbc.update(
                "update task_status set updated_at='2026-10-31T23:00:00+09:00' where user_id=?",
                id);
        var retry = put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.DONE, "2026-11-01");
        assertEquals(OffsetDateTime.parse("2026-10-31T23:00:00+09:00"), retry.updatedAt());
        assertEquals(1, schedules.get(id).revision());
        assertEquals(retry, put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.DONE, null));
    }

    @Test
    void reportDateChangesInvalidateOldSnapshotAndPreserveOtherData() {
        long id = user();
        var initial = schedules.put(id, snapshot(0));
        jdbc.update("update contract set deposit=123456 where user_id=?", id);
        put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.DONE, "2026-11-01");
        assertEquals(initial.balanceDate(), schedules.get(id).balanceDate());
        assertEquals(2, schedules.get(id).revision());
        assertEquals(
                ErrorCode.SCHEDULE_CHANGED,
                assertThrows(ApiException.class, () -> schedules.put(id, snapshot(1))).getCode());
        assertEquals(
                123456L,
                jdbc.queryForObject(
                        "select deposit from contract where user_id=?", Long.class, id));
        put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.TODO, null);
        assertEquals(
                LocalDate.parse("2026-11-01"),
                jdbc.queryForObject(
                        "select move_in_report_date from contract where user_id=?",
                        LocalDate.class,
                        id));
        schedules.put(id, snapshot(2));
        assertEquals(
                LocalDate.parse("2026-11-01"),
                jdbc.queryForObject(
                        "select move_in_report_date from contract where user_id=?",
                        LocalDate.class,
                        id));
    }

    @Test
    void invalidInputAndMissingUserNeverWrite() {
        long id = user();
        for (String day : new String[] {"", "2026-02-30", "2026-1-01", "0000-01-01", "10000-01-01"})
            assertThrows(
                    ApiException.class,
                    () -> put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.DONE, day));
        assertThrows(
                ApiException.class,
                () -> put(id, TaskCode.AGENT_LICENSE, TaskStatus.DONE, "2026-11-01"));
        assertThrows(
                ApiException.class,
                () -> put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.TODO, "2026-11-01"));
        assertThrows(
                ApiException.class,
                () -> put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.SKIPPED, "2026-11-01"));
        assertThrows(ApiException.class, () -> put(id, TaskCode.AGENT_LICENSE, null, null));
        assertEquals(
                ErrorCode.AUTH_REQUIRED,
                assertThrows(
                                ApiException.class,
                                () ->
                                        put(
                                                Long.MAX_VALUE,
                                                TaskCode.AGENT_LICENSE,
                                                TaskStatus.DONE,
                                                null))
                        .getCode());
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from task_status where user_id=?", Integer.class, id));
        assertEquals(0, schedules.get(id).revision());
    }

    @Test
    void reportDateCannotBeInTheFuture() {
        long id = user();
        // 시계는 서울 기준 2026-11-01 0시다. 오늘은 되고 내일은 안 된다.
        put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.DONE, "2026-11-01");
        var error =
                assertThrows(
                        ApiException.class,
                        () -> put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.DONE, "2026-11-02"));
        assertEquals(
                List.of(new FieldErrorDto("doneDate", FieldErrorDto.Reason.OUT_OF_RANGE)),
                error.getErrors());
        assertEquals(
                LocalDate.parse("2026-11-01"),
                jdbc.queryForObject(
                        "select move_in_report_date from contract where user_id=?",
                        LocalDate.class,
                        id));
    }

    @Test
    void foreignerResidenceReportUsesSameDateAndNonApplicableSideIsRejected() {
        long foreigner = user();
        jdbc.update("update users set is_foreigner=true where id=?", foreigner);
        put(foreigner, TaskCode.RESIDENCE_CHANGE_REPORT, TaskStatus.DONE, "2026-10-05");
        assertEquals(
                LocalDate.parse("2026-10-05"),
                jdbc.queryForObject(
                        "select move_in_report_date from contract where user_id=?",
                        LocalDate.class,
                        foreigner));
        // 외국인의 전입신고·내국인의 체류지 변경신고는 비대상이라 같은 칸을 덮지 못한다.
        var foreignerMoveIn =
                assertThrows(
                        ApiException.class,
                        () ->
                                put(
                                        foreigner,
                                        TaskCode.MOVE_IN_REPORT,
                                        TaskStatus.DONE,
                                        "2026-12-09"));
        assertEquals(ErrorCode.VALIDATION_FAILED, foreignerMoveIn.getCode());
        long korean = user();
        assertThrows(
                ApiException.class,
                () -> put(korean, TaskCode.RESIDENCE_CHANGE_REPORT, TaskStatus.DONE, "2026-10-05"));
        assertEquals(
                LocalDate.parse("2026-10-05"),
                jdbc.queryForObject(
                        "select move_in_report_date from contract where user_id=?",
                        LocalDate.class,
                        foreigner));
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from contract where user_id=?", Integer.class, korean));
        // 신고일 없이 상태만 바꾸는 것은 대상 여부와 관계없이 받는다(기존 규칙).
        put(korean, TaskCode.RESIDENCE_CHANGE_REPORT, TaskStatus.DONE, null);
    }

    static TaskSyncRequest.Item item(String code, String status, String at) {
        return new TaskSyncRequest.Item(code, status, at);
    }

    String stored(long id, TaskCode code) {
        return statuses.find(id, code).map(v -> v.status().name()).orElse(null);
    }

    @Test
    void syncKeepsLaterSideClampsFutureAndSkipsUnknownItems() {
        long id = user();
        // 서버 시계는 2026-11-01 00:00 KST. 서버에 이미 있는 값 두 개.
        put(id, TaskCode.DEPOSIT_RATIO, TaskStatus.DONE, null);
        put(id, TaskCode.AGENT_LICENSE, TaskStatus.SKIPPED, null);
        int saved =
                service.sync(
                        id,
                        new TaskSyncRequest(
                                Arrays.asList(
                                        // 서버보다 이르면 서버 값이 남는다.
                                        item("DEPOSIT_RATIO", "TODO", "2026-10-31T20:00:00+09:00"),
                                        // 같은 시각이면 서버 값이 남는다.
                                        item("AGENT_LICENSE", "DONE", "2026-11-01T00:00:00+09:00"),
                                        // 서버에 없는 항목, 같은 코드 두 번이면 늦은 쪽.
                                        item("PROXY_CHECK", "SKIPPED", "2026-10-30T10:00:00+09:00"),
                                        item("PROXY_CHECK", "DONE", "2026-10-30T11:00:00+09:00"),
                                        // 브라우저 시계가 앞서면 지금으로 자른다.
                                        item("LANDLORD_TAX", "DONE", "2030-01-01T00:00:00+09:00"),
                                        // 오래된 화면이 남긴 값은 건너뛴다.
                                        item("OLD_CODE", "DONE", "2026-10-30T10:00:00+09:00"),
                                        item(
                                                "RENT_CONVERSION",
                                                "MAYBE",
                                                "2026-10-30T10:00:00+09:00"),
                                        item("DEFAULTER_LIST", "DONE", "어제"),
                                        item("STANDARD_CLAUSE", "DONE", null),
                                        null)));
        assertEquals(2, saved);
        assertEquals("DONE", stored(id, TaskCode.DEPOSIT_RATIO));
        assertEquals("SKIPPED", stored(id, TaskCode.AGENT_LICENSE));
        assertEquals("DONE", stored(id, TaskCode.PROXY_CHECK));
        assertEquals("DONE", stored(id, TaskCode.LANDLORD_TAX));
        assertEquals(
                OffsetDateTime.parse("2026-11-01T00:00:00+09:00").toInstant(),
                statuses.find(id, TaskCode.LANDLORD_TAX).orElseThrow().updatedAt().toInstant());
        assertNull(stored(id, TaskCode.RENT_CONVERSION));
        assertNull(stored(id, TaskCode.DEFAULTER_LIST));
        // 같은 요청을 다시 보내도 바뀌는 것이 없다(재시도 안전).
        assertEquals(
                0,
                service.sync(
                        id,
                        new TaskSyncRequest(
                                List.of(
                                        item(
                                                "PROXY_CHECK",
                                                "DONE",
                                                "2026-10-30T11:00:00+09:00")))));
        // 동기화는 계약 행을 만들지 않는다(비로그인 값은 상태만 옮긴다).
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from contract where user_id=?", Integer.class, id));
    }

    @Test
    void registryBeforeBalanceStoresDoneAndTodo() {
        long id = user();
        var done = put(id, TaskCode.REGISTRY_BEFORE_BALANCE, TaskStatus.DONE, null);
        assertEquals(TaskCode.REGISTRY_BEFORE_BALANCE, done.taskCode());
        assertEquals(TaskStatus.DONE, done.status());

        var todo = put(id, TaskCode.REGISTRY_BEFORE_BALANCE, TaskStatus.TODO, null);
        assertEquals(TaskCode.REGISTRY_BEFORE_BALANCE, todo.taskCode());
        assertEquals(TaskStatus.TODO, todo.status());
    }

    @Test
    void statusFailureRollsBackReportDateAndRevision() {
        long id = user();
        schedules.put(id, snapshot(0));
        doThrow(new DataAccessResourceFailureException("test write failure"))
                .when(statuses)
                .save(eq(id), any());
        assertThrows(
                DataAccessResourceFailureException.class,
                () -> put(id, TaskCode.MOVE_IN_REPORT, TaskStatus.DONE, "2026-11-01"));
        assertEquals(1, schedules.get(id).revision());
        assertNull(
                jdbc.queryForObject(
                        "select move_in_report_date from contract where user_id=?",
                        LocalDate.class,
                        id));
    }

    @Test
    void concurrentFirstWritesHaveOneRowAndOneTimestamp() throws Exception {
        long id = user();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var start = new CountDownLatch(1);
            Callable<TaskStatusResponse> action =
                    () -> {
                        start.await();
                        return put(id, TaskCode.AGENT_LICENSE, TaskStatus.DONE, null);
                    };
            var a = executor.submit(action);
            var b = executor.submit(action);
            start.countDown();
            assertEquals(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS));
        }
        assertEquals(
                1,
                jdbc.queryForObject(
                        "select count(*) from task_status where user_id=?", Integer.class, id));
        users.deleteById(id);
        ids.remove(id);
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from task_status where user_id=?", Integer.class, id));
    }
}
