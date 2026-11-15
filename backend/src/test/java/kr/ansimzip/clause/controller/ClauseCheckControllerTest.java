package kr.ansimzip.clause.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import kr.ansimzip.clause.service.ClauseCheckService;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.ratelimit.RateLimiter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ClauseCheckController.class)
class ClauseCheckControllerTest {
    static final String URL = "/api/v1/clause-checks";
    @Autowired MockMvc mvc;
    @MockitoBean ClauseCheckService service;
    @MockitoBean RateLimiter limiter;

    MockHttpSession session() {
        var s = new MockHttpSession();
        s.setAttribute("ansimzip.userId", 7L);
        return s;
    }

    String body(String text) {
        return "{\"contractClauseText\":\"" + text + "\"}";
    }

    @Test
    void requiresSession() throws Exception {
        mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body("특약")))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service, limiter);
    }

    @Test
    void rejectsMissingWrongTypeAndBlankAsRequiredWithoutCounting() throws Exception {
        for (String b :
                new String[] {
                    "{}",
                    "null",
                    "[]",
                    "{\"contractClauseText\":null}",
                    "{\"contractClauseText\":1}",
                    "{\"contractClauseText\":true}",
                    "{\"contractClauseText\":[\"a\"]}",
                    body("   "),
                    "{\"text\":\"특약\"}"
                })
            mvc.perform(
                            post(URL)
                                    .session(session())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(b))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors[0].field").value("contractClauseText"))
                    .andExpect(jsonPath("$.errors[0].reason").value("REQUIRED"));
        verifyNoInteractions(service, limiter);
    }

    @Test
    void lengthBoundaryIs3000Utf16Units() throws Exception {
        when(service.submit(7L, "x".repeat(3000))).thenReturn("id");
        mvc.perform(
                        post(URL)
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body("x".repeat(3000))))
                .andExpect(status().isAccepted());
        mvc.perform(
                        post(URL)
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body("x".repeat(3001))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TEXT_TOO_LONG"));
        // 3,000자에서 자르지 않는다: 길이 초과는 서비스까지 가지 않는다.
        verify(service, times(1)).submit(anyLong(), anyString());
        verify(limiter, times(1)).check("llm", "user:7");
    }

    @Test
    void passesOwnerAndNeverReturnsText() throws Exception {
        when(service.submit(7L, "특약")).thenReturn("id");
        mvc.perform(
                        post(URL)
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body("특약")))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Cache-Control", "no-store, private"))
                .andExpect(jsonPath("$.jobId").value("id"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.contractClauseText").doesNotExist());
        verify(limiter).check("llm", "user:7");
    }

    @Test
    void stopsBeforeJobWhenRateLimited() throws Exception {
        doThrow(new ApiException(ErrorCode.RATE_LIMITED)).when(limiter).check("llm", "user:7");
        mvc.perform(
                        post(URL)
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body("특약")))
                .andExpect(status().isTooManyRequests());
        verifyNoInteractions(service);
    }
}
