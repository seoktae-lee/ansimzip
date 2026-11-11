package kr.ansimzip.timeline.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.contract.domain.Contract;
import kr.ansimzip.contract.repository.ContractRepository;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.json.JsonMapper;

class TimelineDatesTest {
    final LocalDate day = LocalDate.parse("2026-11-01");

    @Test
    void boundariesIncludeContractAndExcludeBalance() {
        assertFalse(TimelineService.includes(day.minusDays(1), day, day.plusDays(10)));
        assertTrue(TimelineService.includes(day, day, day.plusDays(10)));
        assertFalse(TimelineService.includes(day.plusDays(10), day, day.plusDays(10)));
        assertTrue(TimelineService.includes(day, null, null));
        assertTrue(TimelineService.includes(day, day, null));
        assertFalse(TimelineService.includes(day, null, day));
    }

    @Test
    void phaseChangesAtKstMidnightAndUnknownDatesStayBefore() {
        assertEquals("BEFORE", TimelineService.currentPhase(null, day, day));
        assertEquals("BEFORE", TimelineService.currentPhase(day.plusDays(1), null, day));
        assertEquals("DURING", TimelineService.currentPhase(day, null, day));
        assertEquals("DURING", TimelineService.currentPhase(day, day.plusDays(1), day));
        assertEquals("AFTER", TimelineService.currentPhase(day, day, day));
        var contracts = mock(ContractRepository.class);
        var events = mock(TimelineEventRepository.class);
        var statuses = mock(TaskStatusRepository.class);
        var users = mock(UserRepository.class);
        var before =
                new TimelineService(
                        contracts,
                        events,
                        statuses,
                        users,
                        mock(RegistryTaskRepository.class),
                        JsonMapper.builder().build(),
                        Clock.fixed(Instant.parse("2026-10-31T14:59:59Z"), ZoneOffset.UTC));
        var after =
                new TimelineService(
                        contracts,
                        events,
                        statuses,
                        users,
                        mock(RegistryTaskRepository.class),
                        JsonMapper.builder().build(),
                        Clock.fixed(Instant.parse("2026-10-31T15:00:00Z"), ZoneOffset.UTC));
        assertEquals("2026-10-31", before.during(null).today());
        assertEquals("2026-11-01", after.during(null).today());
        verifyNoInteractions(contracts, events, statuses, users);
    }

    final ContractRepository contracts = mock(ContractRepository.class);
    final TimelineEventRepository events = mock(TimelineEventRepository.class);
    final TaskStatusRepository statuses = mock(TaskStatusRepository.class);
    final UserRepository users = mock(UserRepository.class);

    TimelineService service(String instant, boolean foreigner, Contract contract) {
        var user = User.dev("dates", OffsetDateTime.now());
        ReflectionTestUtils.setField(user, "isForeigner", foreigner);
        when(users.findById(1L)).thenReturn(Optional.of(user));
        when(contracts.findByUserId(1L)).thenReturn(Optional.ofNullable(contract));
        when(statuses.findAll(1L)).thenReturn(List.of());
        when(events.findByUserIdOrderByDateAscIdAsc(1L)).thenReturn(List.of());
        return new TimelineService(
                contracts,
                events,
                statuses,
                users,
                mock(RegistryTaskRepository.class),
                JsonMapper.builder().build(),
                Clock.fixed(Instant.parse(instant), ZoneOffset.UTC));
    }

    static Contract contract(String start, String balance, Long deposit, Long rent) {
        var value = Contract.forUser(1L);
        value.replaceDates(
                LocalDate.parse(start),
                null,
                LocalDate.parse(balance),
                null,
                null,
                OffsetDateTime.now());
        ReflectionTestUtils.setField(value, "deposit", deposit);
        ReflectionTestUtils.setField(value, "monthlyRent", rent);
        return value;
    }

    @Test
    void afterDDayFlipsAtKstMidnightNotUtc() {
        var c = contract("2026-11-03", "2026-11-28", 150_000_000L, null);
        var late = service("2026-11-26T14:59:59Z", false, c).read(1L, "AFTER", null);
        var midnight = service("2026-11-26T15:00:00Z", false, c).read(1L, "AFTER", null);
        assertEquals("2026-11-26", late.today());
        assertEquals(2L, late.tasks().getFirst().dDay());
        assertEquals("2026-11-27", midnight.today());
        assertEquals(1L, midnight.tasks().getFirst().dDay());
        // 신고 전이라 효력 시각은 없다(예정일로 계산하지 않음).
        assertNull(midnight.tasks().getFirst().effectiveAt());
    }

    @Test
    void nonApplicableTasksAreExcludedFromCountsAndNext() {
        var small = contract("2026-11-03", "2026-11-28", 10_000_000L, 300_000L);
        TimelineResponse korean =
                service("2026-11-27T03:00:00Z", false, small).read(1L, "AFTER", true);
        // 로그인 상태면 foreigner 쿼리는 무시하고 회원 값(내국인)을 쓴다.
        // AFTER 6개 중 LEASE_REPORT, RESIDENCE_CHANGE_REPORT 비대상 -> totalCount 4
        assertEquals(4, korean.totalCount());
        assertEquals(TaskCode.REGISTRY_BEFORE_BALANCE, korean.nextTask().taskCode());
        assertEquals("AFTER", korean.nextTask().phase());
        var foreigner = service("2026-11-27T03:00:00Z", true, small);
        when(statuses.findAll(1L))
                .thenReturn(
                        List.of(
                                status(TaskCode.REGISTRY_BEFORE_BALANCE, TaskStatus.DONE),
                                status(TaskCode.MOVE_IN_REPORT, TaskStatus.DONE)));
        var value = foreigner.read(1L, "AFTER", false);
        // 외국인: MOVE_IN_REPORT, LEASE_REPORT 비대상 -> totalCount 4, DONE 1 (REGISTRY_BEFORE_BALANCE)
        assertEquals(4, value.totalCount());
        assertEquals(1, value.doneCount());
        assertEquals(TaskCode.REGISTRY_AFTER_MOVE_IN, value.nextTask().taskCode());
        assertEquals(6, value.tasks().size());
        assertEquals(
                List.of(1, 2, 3, 4, 5, 6), value.tasks().stream().map(t -> t.order()).toList());
    }

    static TaskStatusResponse status(TaskCode code, TaskStatus value) {
        return new TaskStatusResponse(code, value, OffsetDateTime.now());
    }

    @Test
    void omittedPhaseUsesCurrentAndVisitorUsesForeignerQuery() {
        var c = contract("2026-11-03", "2026-11-28", 150_000_000L, null);
        assertEquals(
                "AFTER", service("2026-11-28T03:00:00Z", false, c).read(1L, null, null).phase());
        assertEquals(
                "DURING", service("2026-11-27T03:00:00Z", false, c).read(1L, null, null).phase());
        var visitor = service("2026-11-27T03:00:00Z", false, null).read(null, "AFTER", true);
        assertEquals("AFTER", visitor.phase());
        assertEquals("BEFORE", visitor.currentPhase());
        assertTrue(visitor.tasks().getFirst().isApplicable());
        assertEquals(TaskCode.REGISTRY_BEFORE_BALANCE, visitor.tasks().getFirst().taskCode());
        assertFalse(visitor.tasks().get(1).isApplicable());
        assertEquals(TaskCode.MOVE_IN_REPORT, visitor.tasks().get(1).taskCode());
        assertTrue(visitor.tasks().getLast().isApplicable());
        assertNull(visitor.tasks().getLast().dueDate());
        var before = service("2026-11-27T03:00:00Z", false, null).read(null, null, null);
        assertEquals("BEFORE", before.phase());
        assertEquals(5, before.totalCount());
        assertEquals(TaskCode.RENT_CONVERSION, before.tasks().get(2).taskCode());
    }

    @Test
    void eventsAppearInExactlyOnePhaseWhenContractAndBalanceShareDay() {
        var day = LocalDate.parse("2026-11-10");
        for (var date : List.of(day.minusDays(1), day, day.plusDays(1))) {
            int hits = 0;
            for (var phase : TimelineService.PHASES)
                if (TimelineService.inPhase(phase, date, day, day)) hits++;
            assertEquals(1, hits, date.toString());
        }
        assertTrue(TimelineService.inPhase("AFTER", day, day, day));
        assertTrue(TimelineService.inPhase("BEFORE", day, null, null));
        assertFalse(TimelineService.inPhase("AFTER", day, null, null));
    }

    @Test
    void withoutContractDateBeforeStopsAtBalanceSoAfterNeverOverlaps() {
        var balance = LocalDate.parse("2026-12-01");
        assertTrue(TimelineService.inPhase("AFTER", balance, null, balance));
        assertFalse(TimelineService.inPhase("BEFORE", balance, null, balance));
        var eve = balance.minusDays(1);
        assertTrue(TimelineService.inPhase("BEFORE", eve, null, balance));
        assertTrue(TimelineService.inPhase("DURING", eve, null, balance));
        assertFalse(TimelineService.inPhase("AFTER", eve, null, balance));
    }

    @Test
    void noContractRowMeansNoEventsEvenIfRowsExist() {
        var service = service("2026-11-27T03:00:00Z", false, null);
        var row = mock(TimelineEvent.class);
        when(events.findByUserIdOrderByDateAscIdAsc(1L)).thenReturn(List.of(row));
        for (var phase : TimelineService.PHASES)
            assertEquals(List.of(), service.read(1L, phase, null).events(), phase);
        verify(events, never()).findByUserIdOrderByDateAscIdAsc(1L);
    }

    @Test
    void storedAddressDecidesLeaseReportRegion() {
        var county = contract("2026-11-03", "2026-11-28", 100_000_000L, null);
        ReflectionTestUtils.setField(
                county,
                "address",
                "{\"roadAddress\":\"충청남도 예산군 예산읍 천변로 1\",\"jibunAddress\":\"x\"}");
        var value = service("2026-11-27T03:00:00Z", false, county).read(1L, "AFTER", null);
        var lease = value.tasks().get(2);
        assertEquals(TaskCode.LEASE_REPORT, lease.taskCode());
        assertFalse(lease.isApplicable());
        assertEquals(4, value.totalCount());
        // 저장 형식이 깨졌으면 주소 없이 금액 기준만 쓴다.
        ReflectionTestUtils.setField(county, "address", "not json");
        assertTrue(
                service("2026-11-27T03:00:00Z", false, county)
                        .read(1L, "AFTER", null)
                        .tasks()
                        .get(2)
                        .isApplicable());
    }
}
