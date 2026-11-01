package kr.ansimzip.timeline.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.*;
import java.util.*;
import kr.ansimzip.common.ai.*;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.job.*;
import kr.ansimzip.timeline.service.ScheduleExtractionService.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class ScheduleExtractionServiceTest {
    @Test
    void relativeWeekUsesMondayBoundaryAcrossSundayAndNewYear() {
        assertThat(ScheduleExtractionService.nextWeekMonday(LocalDate.of(2026, 11, 1)))
                .isEqualTo(LocalDate.of(2026, 11, 2));
        assertThat(ScheduleExtractionService.nextWeekMonday(LocalDate.of(2026, 11, 2)))
                .isEqualTo(LocalDate.of(2026, 11, 9));
        assertThat(ScheduleExtractionService.nextWeekMonday(LocalDate.of(2026, 12, 31)))
                .isEqualTo(LocalDate.of(2027, 1, 4));
    }

    LocalDate today = LocalDate.of(2026, 11, 1);

    @Test
    void validatesDateTimeAndSupportedUniqueTypes() {
        for (List<RawCandidate> values :
                List.of(
                        List.of(new RawCandidate("MOVE_IN_REPORT", "2026-11-02", null)),
                        List.of(new RawCandidate("BALANCE", "2026-02-30", null)),
                        List.of(new RawCandidate("BALANCE", "0000-01-01", null)),
                        List.of(new RawCandidate("BALANCE", "2026-11-02", "10:00")),
                        List.of(new RawCandidate("DOWN_PAYMENT", "2026-11-02", "24:00")),
                        List.of(
                                new RawCandidate("BALANCE", "2026-11-02", null),
                                new RawCandidate("BALANCE", "2026-11-03", null)))) {
            assertThatThrownBy(() -> ScheduleExtractionService.result(new RawResult(values), today))
                    .isInstanceOf(RuntimeException.class);
        }
        assertThatThrownBy(() -> ScheduleExtractionService.result(new RawResult(null), today))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    void emptyIsOnlySuccessfulEmptyList() {
        var r = ScheduleExtractionService.result(new RawResult(List.of()), today);
        assertThat(r.isEmpty()).isTrue();
        assertThat(r.candidates()).isEmpty();
    }

    @Test
    void generatesIdentifiersAndFlagsWithoutPersonalText() {
        var r =
                ScheduleExtractionService.result(
                        new RawResult(
                                List.of(
                                        new RawCandidate("DOWN_PAYMENT", "2026-11-03", "14:30"),
                                        new RawCandidate("BALANCE", "2026-11-02", null),
                                        new RawCandidate("BROKER_FEE", "2026-10-31", null))),
                        today);
        assertThat(r.candidates()).extracting(c -> c.tempId()).containsExactly("c1", "c2", "c3");
        assertThat(r.candidates())
                .extracting(c -> c.flag().code())
                .containsExactly("DATE_ORDER", "DATE_ORDER", "PAST_DATE");
        assertThat(r.candidates()).allMatch(c -> c.title() == null);
    }

    @Test
    void masksBeforeBackgroundWorkAndUsesKstClock() throws Exception {
        JobService jobs = mock(JobService.class);
        LlmClient llm = mock(LlmClient.class);
        var raw = new RawResult(List.of());
        when(llm.completeJson(any(), eq(RawResult.class))).thenReturn(raw);
        when(jobs.submit(any(), anyLong(), anyList(), any())).thenReturn("job");
        new ScheduleExtractionService(
                        jobs,
                        llm,
                        Clock.fixed(Instant.parse("2026-10-31T16:00:00Z"), ZoneOffset.UTC))
                .submit(7, "[김안심] +82 10-1234-5678 2026-11-28");
        var work = ArgumentCaptor.forClass(JobWork.class);
        verify(jobs).submit(eq(JobType.SCHEDULE_EXTRACTION), eq(7L), eq(List.of()), work.capture());
        assertThat(work.getValue().run(mock(JobContext.class)).body()).isNotNull();
        var prompt = ArgumentCaptor.forClass(LlmPrompt.class);
        verify(llm).completeJson(prompt.capture(), eq(RawResult.class));
        assertThat(prompt.getValue().user())
                .doesNotContain("김안심", "1234-5678")
                .contains("2026-11-28");
        assertThat(prompt.getValue().system()).contains("2026-11-01T01:00+09:00");
    }

    @Test
    void modelFailureNeverBecomesEmptySuccessOrLogsCause() throws Exception {
        JobService jobs = mock(JobService.class);
        LlmClient llm = mock(LlmClient.class);
        when(llm.completeJson(any(), eq(RawResult.class)))
                .thenThrow(new RuntimeException("private text"));
        new ScheduleExtractionService(jobs, llm, Clock.systemUTC()).submit(7, "text");
        var work = ArgumentCaptor.forClass(JobWork.class);
        verify(jobs).submit(any(), anyLong(), anyList(), work.capture());
        assertThatThrownBy(() -> work.getValue().run(mock(JobContext.class)))
                .isInstanceOfSatisfying(
                        JobFailedException.class,
                        e -> {
                            assertThat(e.getCode()).isEqualTo(ErrorCode.EXTRACTION_FAILED);
                            assertThat(e.getCause()).isNull();
                            assertThat(e.getMessage()).doesNotContain("private");
                        });
    }
}
