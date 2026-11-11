package kr.ansimzip.timeline;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.OffsetDateTime;
import kr.ansimzip.timeline.controller.TaskStatusController;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.service.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TaskStatusController.class)
class TaskStatusControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean TaskStatusService service;
    @MockitoBean TimelineService timeline;

    MockHttpSession session() {
        var session = new MockHttpSession();
        session.setAttribute("ansimzip.userId", 7L);
        return session;
    }

    @Test
    void requiresLogin() throws Exception {
        mvc.perform(
                        put("/api/v1/tasks/AGENT_LICENSE/status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        verifyNoInteractions(service);
    }

    @Test
    void rejectsUnknownCodeAndInvalidBody() throws Exception {
        mvc.perform(
                        put("/api/v1/tasks/UNKNOWN/status")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"status\":\"DONE\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        for (String body :
                new String[] {
                    "{}",
                    "{\"status\":null}",
                    "{\"status\":1}",
                    "{\"status\":true}",
                    "{\"status\":\"INVALID\"}",
                    "null",
                    "{"
                }) {
            mvc.perform(
                            put("/api/v1/tasks/AGENT_LICENSE/status")
                                    .session(session())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void usesSessionOwnerAndReturnsSavedTimestamp() throws Exception {
        var body = new TaskStatusRequest(TaskStatus.DONE, null);
        var now = OffsetDateTime.parse("2026-11-01T09:00:00+09:00");
        when(service.put(7L, TaskCode.AGENT_LICENSE, body))
                .thenReturn(new TaskStatusResponse(TaskCode.AGENT_LICENSE, TaskStatus.DONE, now));
        mvc.perform(
                        put("/api/v1/tasks/AGENT_LICENSE/status")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"status\":\"DONE\",\"userId\":999}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.taskCode").value("AGENT_LICENSE"))
                .andExpect(jsonPath("$.status").value("DONE"))
                .andExpect(jsonPath("$.updatedAt").value("2026-11-01T09:00:00+09:00"));
        verify(service).put(7L, TaskCode.AGENT_LICENSE, body);
    }

    @Test
    void syncRequiresLoginAndArrayWithinLimit() throws Exception {
        mvc.perform(
                        post("/api/v1/tasks/sync")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"statuses\":[]}"))
                .andExpect(status().isUnauthorized());
        String many =
                "{\"statuses\":["
                        + String.join(",", java.util.Collections.nCopies(101, "{}"))
                        + "]}";
        for (String body : new String[] {"{}", "{\"statuses\":null}", "{\"statuses\":{}}", many})
            mvc.perform(
                            post("/api/v1/tasks/sync")
                                    .session(session())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(service, timeline);
    }

    @Test
    void syncReturnsCurrentPhaseTimelineForSessionOwner() throws Exception {
        mvc.perform(
                        post("/api/v1/tasks/sync")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"statuses\":[{\"taskCode\":\"DEPOSIT_RATIO\",\"status\":\"DONE\","
                                                + "\"updatedAt\":\"2026-11-01T20:00:00+09:00\"}]}"))
                .andExpect(status().isOk())
                .andExpect(
                        header().string(
                                        "Cache-Control",
                                        org.hamcrest.Matchers.containsString("no-store")));
        var order = inOrder(service, timeline);
        order.verify(service).sync(eq(7L), ArgumentMatchers.any());
        order.verify(timeline).read(7L, null, false);
    }
}
