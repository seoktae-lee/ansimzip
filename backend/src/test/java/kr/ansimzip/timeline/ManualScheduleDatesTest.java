package kr.ansimzip.timeline;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import kr.ansimzip.contract.domain.Contract;
import kr.ansimzip.contract.repository.ContractRepository;
import kr.ansimzip.timeline.repository.TimelineEventRepository;
import kr.ansimzip.timeline.service.ManualScheduleService;
import org.junit.jupiter.api.Test;

class ManualScheduleDatesTest {
    @Test
    void kstMidnightChangesServerDayEvenWithUtcClock() {
        var contracts = mock(ContractRepository.class);
        var events = mock(TimelineEventRepository.class);
        when(contracts.lockUser(1)).thenReturn(Optional.of(1L));
        var contract = Contract.forUser(1);
        contract.replaceDates(
                LocalDate.of(2026, 11, 2), null, null, null, null, OffsetDateTime.now());
        when(contracts.findByUserId(1)).thenReturn(Optional.of(contract));
        when(events.findByUserIdAndSourceOrderBySortOrderAscIdAsc(1, "USER")).thenReturn(List.of());
        var before =
                new ManualScheduleService(
                                contracts,
                                events,
                                Clock.fixed(Instant.parse("2026-11-01T14:59:59Z"), ZoneOffset.UTC))
                        .get(1);
        var after =
                new ManualScheduleService(
                                contracts,
                                events,
                                Clock.fixed(Instant.parse("2026-11-01T15:00:00Z"), ZoneOffset.UTC))
                        .get(1);
        assertEquals(1, before.contract().dDay());
        assertEquals(0, after.contract().dDay());
        assertEquals("2026-11-02", after.today());
    }

    @Test
    void leapDayAndNullDatesHaveNoClientTimezoneDependency() {
        assertEquals(
                2,
                ManualScheduleService.boundary(LocalDate.of(2028, 3, 1), LocalDate.of(2028, 2, 28))
                        .dDay());
        assertEquals(
                -1,
                ManualScheduleService.boundary(LocalDate.of(2028, 2, 28), LocalDate.of(2028, 2, 29))
                        .dDay());
        assertNull(ManualScheduleService.boundary(null, LocalDate.of(2028, 2, 29)).dDay());
    }
}
