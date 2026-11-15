package kr.ansimzip.easy.service;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.easy.client.EasyAiClient;
import kr.ansimzip.easy.dto.EasyTextMode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class EasyTextServiceTest {

    final EasyAiClient client = mock(EasyAiClient.class);
    final EasyTextQuota quota = mock(EasyTextQuota.class);
    final EasyTextService service = new EasyTextService(client, quota);
    final EasyTextQuota.Use use = new EasyTextQuota.Use(7L, "2026-11-14", 9);

    @BeforeEach
    void setUp() {
        given(quota.take(7L)).willReturn(use);
    }

    @Test
    void 결과와_남은_횟수를_돌려주고_600자로_자른다() {
        given(client.complete(anyString(), eq("만기 통지"))).willReturn("가".repeat(700));

        var response = service.convert(7L, EasyTextMode.INTERPRET, "만기 통지", "ko");

        assertThat(response.mode()).isEqualTo(EasyTextMode.INTERPRET);
        assertThat(response.remainingToday()).isEqualTo(9);
        assertThat(response.result()).hasSize(600).endsWith("…");
    }

    @Test
    void 해석은_고른_언어로_바꾸기는_언제나_한국어로_지시한다() {
        given(client.complete(anyString(), anyString())).willReturn("ok");

        service.convert(7L, EasyTextMode.INTERPRET, "글", "vi");
        verify(client).complete(contains("쉬운 베트남어로"), eq("글"));

        service.convert(7L, EasyTextMode.REPHRASE, "text", "en");
        verify(client).complete(contains("결과는 한국어로"), eq("text"));
    }

    @Test
    void 바꾸기는_특약_문구를_새로_짓지_않게_지시한다() {
        assertThat(EasyTextPrompts.system(EasyTextMode.REPHRASE, "ko"))
                .contains("특약 조항 문구")
                .contains("새로 지어 쓰지 마");
    }

    @Test
    void AI가_실패하면_횟수를_돌려준다() {
        given(client.complete(anyString(), anyString()))
                .willThrow(new ApiException(ErrorCode.LLM_FAILED));

        assertThatThrownBy(() -> service.convert(7L, EasyTextMode.INTERPRET, "글", "ko"))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.LLM_FAILED));
        verify(quota).refund(use);
    }

    @Test
    void 공급자_한도_초과면_오늘을_멈추고_AI_QUOTA_EXCEEDED() {
        given(client.complete(anyString(), anyString()))
                .willThrow(new EasyAiClient.QuotaExhaustedException());

        assertThatThrownBy(() -> service.convert(7L, EasyTextMode.INTERPRET, "글", "ko"))
                .isInstanceOfSatisfying(
                        ApiException.class,
                        e -> assertThat(e.getCode()).isEqualTo(ErrorCode.AI_QUOTA_EXCEEDED));
        verify(quota).exhaustToday(use);
        verify(quota, never()).refund(any());
    }
}
