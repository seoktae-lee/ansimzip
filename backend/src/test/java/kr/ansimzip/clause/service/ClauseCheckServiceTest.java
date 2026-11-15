package kr.ansimzip.clause.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.*;
import kr.ansimzip.clause.dto.ClauseCheckResult;
import kr.ansimzip.clause.dto.ClauseCheckStatus;
import kr.ansimzip.clause.dto.StandardClause;
import kr.ansimzip.clause.service.ClauseCheckService.RawItem;
import kr.ansimzip.clause.service.ClauseCheckService.RawResult;
import kr.ansimzip.common.ai.LlmClient;
import kr.ansimzip.common.ai.LlmPrompt;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.common.job.*;
import kr.ansimzip.common.privacy.Masker;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class ClauseCheckServiceTest {
    StandardClauseCatalog catalog = new StandardClauseCatalog(JsonMapper.builder().build());
    List<StandardClause> clauses = catalog.all();
    String c1 = "NO_NEW_MORTGAGE_UNTIL_MOVE_IN";
    String c2 = "REMEDY_FOR_NEW_MORTGAGE";
    String c3 = "UNDISCLOSED_PRIORITY_OR_TAX";

    RawResult raw(String s1, String s2, String s3) {
        return new RawResult(
                List.of(new RawItem(c1, s1), new RawItem(c2, s2), new RawItem(c3, s3)));
    }

    @Test
    void maskingLeavesOfficialTextUntouched() {
        // 원문을 다시 마스킹해도 바뀌면 안 된다 (LlmClient 가 user 전체를 마스킹한다).
        for (StandardClause c : clauses)
            assertThat(Masker.mask(c.originalText())).isEqualTo(c.originalText());
    }

    @Test
    void sortsByOfficialOrderNotModelOrder() {
        var shuffled =
                new RawResult(
                        List.of(
                                new RawItem(c3, "UNCLEAR"),
                                new RawItem(c1, "INCLUDED"),
                                new RawItem(c2, "INCLUDED")));
        assertThat(ClauseCheckService.result(clauses, shuffled).items())
                .extracting(ClauseCheckResult.Item::clauseCode)
                .containsExactly(c1, c2, c3);
    }

    @Test
    void requestMessageJoinsOnlyMissingOfficialTextInOrder() {
        var r = ClauseCheckService.result(clauses, raw("MISSING", "INCLUDED", "MISSING"));
        assertThat(r.requestMessage())
                .isEqualTo(
                        ClauseCheckService.GREETING
                                + "\n\n"
                                + clauses.get(0).originalText()
                                + "\n\n"
                                + clauses.get(2).originalText());
    }

    @Test
    void requestMessageIsEmptyWhenUnclearOrNothingMissing() {
        assertThat(
                        ClauseCheckService.result(clauses, raw("MISSING", "UNCLEAR", "MISSING"))
                                .requestMessage())
                .isEmpty();
        assertThat(
                        ClauseCheckService.result(clauses, raw("INCLUDED", "INCLUDED", "INCLUDED"))
                                .requestMessage())
                .isEmpty();
        assertThat(
                        ClauseCheckService.result(clauses, raw("UNCLEAR", "UNCLEAR", "UNCLEAR"))
                                .requestMessage())
                .isEmpty();
    }

    @Test
    void statusesAreKeptAsReturned() {
        var r = ClauseCheckService.result(clauses, raw("INCLUDED", "MISSING", "UNCLEAR"));
        assertThat(r.items())
                .extracting(ClauseCheckResult.Item::status)
                .containsExactly(
                        ClauseCheckStatus.INCLUDED,
                        ClauseCheckStatus.MISSING,
                        ClauseCheckStatus.UNCLEAR);
    }

    @Test
    void rejectsMalformedOutputInsteadOfRepairing() {
        List<RawResult> bad =
                new ArrayList<>(
                        List.of(
                                new RawResult(null),
                                new RawResult(List.of()),
                                new RawResult(
                                        List.of(
                                                new RawItem(c1, "INCLUDED"),
                                                new RawItem(c2, "INCLUDED"))),
                                raw("INCLUDED", "INCLUDED", "included"),
                                raw("INCLUDED", "INCLUDED", "UNKNOWN"),
                                raw("INCLUDED", "INCLUDED", null),
                                new RawResult(
                                        List.of(
                                                new RawItem(c1, "INCLUDED"),
                                                new RawItem(c1, "MISSING"),
                                                new RawItem(c3, "UNCLEAR"))),
                                new RawResult(
                                        List.of(
                                                new RawItem(c1, "INCLUDED"),
                                                new RawItem(c2, "INCLUDED"),
                                                new RawItem("EXTRA_CODE", "INCLUDED"))),
                                new RawResult(
                                        List.of(
                                                new RawItem(c1, "INCLUDED"),
                                                new RawItem(c2, "INCLUDED"),
                                                new RawItem(c3, "INCLUDED"),
                                                new RawItem(c3, "INCLUDED")))));
        var withNullItem = new ArrayList<RawItem>();
        withNullItem.add(new RawItem(c1, "INCLUDED"));
        withNullItem.add(null);
        withNullItem.add(new RawItem(c3, "INCLUDED"));
        bad.add(new RawResult(withNullItem));
        bad.add(null);
        for (RawResult r : bad)
            assertThatThrownBy(() -> ClauseCheckService.result(clauses, r))
                    .isInstanceOf(RuntimeException.class);
    }

    @Test
    void submitsMaskedTextWithOfficialClausesAndOwner() throws Exception {
        JobService jobs = mock(JobService.class);
        LlmClient llm = mock(LlmClient.class);
        when(llm.completeJson(any(), eq(RawResult.class)))
                .thenReturn(raw("INCLUDED", "INCLUDED", "INCLUDED"));
        new ClauseCheckService(jobs, llm, catalog)
                .submit(7, "[김안심] 임차인 010-1234-5678 특약: 다음날까지 담보권 설정 금지");
        var work = ArgumentCaptor.forClass(JobWork.class);
        verify(jobs).submit(eq(JobType.CLAUSE_CHECK), eq(7L), eq(List.of()), work.capture());
        assertThat(work.getValue().run(mock(JobContext.class)).body()).isNotNull();
        var prompt = ArgumentCaptor.forClass(LlmPrompt.class);
        verify(llm).completeJson(prompt.capture(), eq(RawResult.class));
        assertThat(prompt.getValue().user())
                .doesNotContain("김안심", "1234-5678")
                .contains("다음날까지 담보권 설정 금지")
                .contains(c1, c2, c3);
        for (StandardClause c : clauses)
            assertThat(prompt.getValue().user()).contains(c.originalText());
        assertThat(prompt.getValue().system()).contains("명령").contains("쓰지 않는다");
    }

    @Test
    void everyFailureBecomesSafeJobCodeWithoutCause() throws Exception {
        for (Throwable failure :
                List.of(
                        new RuntimeException("private 계약 원문"),
                        new kr.ansimzip.common.error.ApiException(ErrorCode.LLM_FAILED),
                        new kr.ansimzip.common.error.ApiException(
                                ErrorCode.EXTERNAL_API_TIMEOUT))) {
            JobService jobs = mock(JobService.class);
            LlmClient llm = mock(LlmClient.class);
            when(llm.completeJson(any(), eq(RawResult.class))).thenThrow(failure);
            new ClauseCheckService(jobs, llm, catalog).submit(7, "특약");
            var work = ArgumentCaptor.forClass(JobWork.class);
            verify(jobs).submit(any(), anyLong(), anyList(), work.capture());
            assertThatThrownBy(() -> work.getValue().run(mock(JobContext.class)))
                    .isInstanceOfSatisfying(
                            JobFailedException.class,
                            e -> {
                                assertThat(e.getCode()).isEqualTo(ErrorCode.CLAUSE_CHECK_FAILED);
                                assertThat(e.getCause()).isNull();
                                assertThat(e.getMessage()).doesNotContain("private");
                            });
        }
    }

    @Test
    void invalidModelOutputFailsTheJob() throws Exception {
        JobService jobs = mock(JobService.class);
        LlmClient llm = mock(LlmClient.class);
        when(llm.completeJson(any(), eq(RawResult.class)))
                .thenReturn(raw("INCLUDED", "INCLUDED", "WRONG"));
        new ClauseCheckService(jobs, llm, catalog).submit(7, "특약");
        var work = ArgumentCaptor.forClass(JobWork.class);
        verify(jobs).submit(any(), anyLong(), anyList(), work.capture());
        assertThatThrownBy(() -> work.getValue().run(mock(JobContext.class)))
                .isInstanceOf(JobFailedException.class);
    }
}
