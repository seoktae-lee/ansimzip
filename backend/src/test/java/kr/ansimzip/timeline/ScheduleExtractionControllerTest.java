package kr.ansimzip.timeline;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import kr.ansimzip.common.error.*;
import kr.ansimzip.common.ratelimit.RateLimiter;
import kr.ansimzip.timeline.controller.ScheduleExtractionController;
import kr.ansimzip.timeline.service.ScheduleExtractionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ScheduleExtractionController.class)
class ScheduleExtractionControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean ScheduleExtractionService service;
    @MockitoBean RateLimiter limiter;

    MockHttpSession session() {
        var s = new MockHttpSession();
        s.setAttribute("ansimzip.userId", 7L);
        return s;
    }

    @Test
    void requiresSession() throws Exception {
        mvc.perform(
                        post("/api/v1/schedule-extractions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"text\":\"text\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service, limiter);
    }

    @Test
    void validatesTextBeforeCounting() throws Exception {
        for (String b :
                new String[] {
                    "{}", "null", "{\"text\":1}", "{\"text\":true}", "{\"text\":\"   \"}"
                })
            mvc.perform(
                            post("/api/v1/schedule-extractions")
                                    .session(session())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(b))
                    .andExpect(status().isBadRequest());
        mvc.perform(
                        post("/api/v1/schedule-extractions")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"text\":\"" + "x".repeat(3001) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TEXT_TOO_LONG"));
        verifyNoInteractions(service, limiter);
    }

    @Test
    void passesOwnerAndNeverReturnsText() throws Exception {
        when(service.submit(7L, "text")).thenReturn("id");
        mvc.perform(
                        post("/api/v1/schedule-extractions")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"text\":\"text\"}"))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Cache-Control", "no-store, private"))
                .andExpect(jsonPath("$.jobId").value("id"))
                .andExpect(jsonPath("$.text").doesNotExist());
        verify(limiter).check("llm", "user:7");
    }

    @Test
    void stopsBeforeJobWhenRateLimited() throws Exception {
        doThrow(new ApiException(ErrorCode.RATE_LIMITED)).when(limiter).check("llm", "user:7");
        mvc.perform(
                        post("/api/v1/schedule-extractions")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"text\":\"text\"}"))
                .andExpect(status().isTooManyRequests());
        verifyNoInteractions(service);
    }
}
