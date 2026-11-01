package kr.ansimzip.timeline.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import kr.ansimzip.auth.repository.UserRepository;
import kr.ansimzip.contract.repository.ContractRepository;
import kr.ansimzip.timeline.repository.*;
import org.junit.jupiter.api.Test;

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
                        Clock.fixed(Instant.parse("2026-10-31T14:59:59Z"), ZoneOffset.UTC));
        var after =
                new TimelineService(
                        contracts,
                        events,
                        statuses,
                        users,
                        Clock.fixed(Instant.parse("2026-10-31T15:00:00Z"), ZoneOffset.UTC));
        assertEquals("2026-10-31", before.during(null).today());
        assertEquals("2026-11-01", after.during(null).today());
        verifyNoInteractions(contracts, events, statuses, users);
    }
}
