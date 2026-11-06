package kr.ansimzip.timeline;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.common.error.*;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.dto.ManualScheduleRequest.*;
import kr.ansimzip.timeline.repository.TimelineEventRepository;
import kr.ansimzip.timeline.service.ManualScheduleService;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest
@Import(ManualScheduleStorageTest.TimeConfig.class)
class ManualScheduleStorageTest {
    @TestConfiguration
    static class TimeConfig {
        @Bean
        @Primary
        Clock scheduleTestClock() {
            return Clock.fixed(Instant.parse("2026-11-01T00:00:00Z"), ZoneOffset.UTC);
        }
    }

    @Autowired ManualScheduleService service;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;
    @MockitoSpyBean TimelineEventRepository eventRepository;
    final List<Long> ids = new ArrayList<>();

    long user() {
        long id =
                users.saveAndFlush(
                                User.dev(
                                        "store-" + UUID.randomUUID().toString().substring(0, 8),
                                        OffsetDateTime.now()))
                        .getId();
        ids.add(id);
        return id;
    }

    @AfterEach
    void cleanup() {
        for (long id : ids) users.deleteById(id);
    }

    ManualScheduleRequest request(long rev, String down, String balance, List<Extra> extras) {
        return new ManualScheduleRequest(
                rev, down, down == null ? null : "14:00", balance, balance, down, extras);
    }

    Extra extra(String key, String title) {
        return new Extra(key, Kind.MOVE_IN, title, "2026-11-21", null);
    }

    @Test
    void rejectsContractDateNotBeforeLeaseEndWithoutMutation() {
        long id = user();
        service.put(id, request(0, "2026-11-10", null, List.of()));
        jdbc.update("update contract set lease_end_date='2027-12-01' where user_id=?", id);
        for (String down : List.of("2028-01-01", "2027-12-01")) {
            var error =
                    assertThrows(
                            ApiException.class,
                            () -> service.put(id, request(1, down, null, List.of())));
            assertEquals(
                    List.of(
                            new FieldErrorDto(
                                    "downPaymentDate", FieldErrorDto.Reason.OUT_OF_RANGE)),
                    error.getErrors());
        }
        assertEquals("2026-11-10", service.get(id).downPaymentDate());
        assertEquals(
                "2027-11-30",
                service.put(id, request(1, "2027-11-30", null, List.of())).downPaymentDate());
    }

    @Test
    void clientKeyUsedByAnotherSourceIsValidationErrorNotServerError() {
        long id = user();
        jdbc.update(
                "insert into timeline_event (user_id, client_key, event_type, source, title, date)"
                        + " values (?, 'shared', 'OTHER', 'EXTRACTED', '추출', current_date)",
                id);
        var error =
                assertThrows(
                        ApiException.class,
                        () ->
                                service.put(
                                        id,
                                        request(
                                                0,
                                                "2026-11-10",
                                                null,
                                                List.of(
                                                        extra("ok", "이사"),
                                                        extra("shared", "겹침")))));
        assertEquals(
                List.of(new FieldErrorDto("extras[1]", FieldErrorDto.Reason.INVALID_FORMAT)),
                error.getErrors());
        assertEquals(0, service.get(id).revision());
    }

    @Test
    void persistsAllFieldsAndSeparatesOwners() {
        long a = user(), b = user();
        assertEquals(0, service.get(a).revision());
        var saved =
                service.put(a, request(0, "2026-11-10", "2026-11-20", List.of(extra("row", "이사"))));
        assertEquals(1, saved.revision());
        assertEquals("14:00", saved.downPaymentTime());
        assertEquals("2026-11-01", saved.today());
        assertEquals(9, saved.contract().dDay());
        assertEquals(5, saved.events().size());
        assertEquals(saved, service.get(a));
        assertEquals(0, service.get(b).revision());
        service.put(b, request(0, "2026-11-11", null, List.of(extra("row", "다른 사용자"))));
        assertEquals("이사", service.get(a).extras().getFirst().title());
        var revised =
                service.put(
                        a, request(1, "2026-11-10", "2026-11-22", List.of(extra("row", "이사 수정"))));
        assertEquals(saved.events().getLast().id(), revised.events().getLast().id());
    }

    @Test
    void rejectsStaleRevisionAndInvalidSnapshotWithoutMutation() {
        long id = user();
        var saved =
                service.put(
                        id, request(0, "2026-11-10", "2026-11-20", List.of(extra("row", "이사"))));
        assertEquals(
                ErrorCode.SCHEDULE_CHANGED,
                assertThrows(
                                ApiException.class,
                                () -> service.put(id, request(0, null, null, List.of())))
                        .getCode());
        assertThrows(
                ApiException.class,
                () -> service.put(id, request(1, "2026-02-30", null, List.of())));
        assertThrows(
                ApiException.class,
                () -> service.put(id, request(1, "2026-11-10", "2026-11-09", List.of())));
        assertThrows(
                ApiException.class,
                () ->
                        service.put(
                                id,
                                request(
                                        1,
                                        null,
                                        null,
                                        List.of(extra("same", "a"), extra("same", "b")))));
        assertEquals(saved, service.get(id));
    }

    @Test
    void preservesMetadataAndExtractedEventsAndSupportsClearing() {
        long id = user();
        service.put(id, request(0, "2026-11-10", "2026-11-20", List.of(extra("row", "이사"))));
        jdbc.update(
                "update contract set deposit=123456, house_type='VILLA', lease_end_date='2026-12-31' where user_id=?",
                id);
        jdbc.update(
                "insert into timeline_event(user_id,event_type,source,title,date) values(?,'OTHER','EXTRACTED','protected','2026-11-21')",
                id);
        assertThrows(
                ApiException.class,
                () -> service.put(id, request(1, "2026-11-10", "2027-01-01", List.of())));
        service.put(id, request(1, null, null, List.of()));
        var cleared = service.get(id);
        assertNull(cleared.downPaymentDate());
        assertNull(cleared.downPaymentTime());
        assertTrue(cleared.events().isEmpty());
        assertEquals(2, cleared.revision());
        assertEquals(
                123456L,
                jdbc.queryForObject(
                        "select deposit from contract where user_id=?", Long.class, id));
        assertEquals(
                1,
                jdbc.queryForObject(
                        "select count(*) from timeline_event where user_id=? and source='EXTRACTED'",
                        Integer.class,
                        id));
        users.deleteById(id);
        ids.remove(id);
        assertEquals(
                0,
                jdbc.queryForObject(
                        "select count(*) from timeline_event where user_id=?", Integer.class, id));
    }

    @Test
    void databaseFailureRollsBackContractAndDeletedEventsTogether() {
        long id = user();
        var saved =
                service.put(
                        id, request(0, "2026-11-10", "2026-11-20", List.of(extra("row", "이사"))));
        doThrow(new IllegalStateException("test database write failure"))
                .when(eventRepository)
                .saveAllAndFlush(anyList());
        assertThrows(
                IllegalStateException.class,
                () ->
                        service.put(
                                id,
                                request(
                                        1,
                                        "2026-11-11",
                                        "2026-11-22",
                                        List.of(extra("row2", "수정")))));
        assertEquals(saved, service.get(id));
    }

    @Test
    void concurrentFirstSaveHasOneWinner() throws Exception {
        long id = user();
        try (var executor = Executors.newFixedThreadPool(2)) {
            Callable<String> save =
                    () -> {
                        try {
                            service.put(id, request(0, "2026-11-10", null, List.of()));
                            return "saved";
                        } catch (ApiException error) {
                            return error.getCode().name();
                        }
                    };
            var results = executor.invokeAll(List.of(save, save));
            var values =
                    List.of(
                            results.get(0).get(10, TimeUnit.SECONDS),
                            results.get(1).get(10, TimeUnit.SECONDS));
            assertEquals(1, values.stream().filter("saved"::equals).count());
            assertEquals(1, values.stream().filter("SCHEDULE_CHANGED"::equals).count());
            assertEquals(1, service.get(id).revision());
        }
    }
}
