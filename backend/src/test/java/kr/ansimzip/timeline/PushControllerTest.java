package kr.ansimzip.timeline;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import kr.ansimzip.common.push.PushSender;
import kr.ansimzip.timeline.controller.PushController;
import kr.ansimzip.timeline.service.PushSubscriptionService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PushController.class)
class PushControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean PushSubscriptionService service;
    @MockitoBean PushSender sender;

    MockHttpSession session() {
        var session = new MockHttpSession();
        session.setAttribute("ansimzip.userId", 7L);
        return session;
    }

    @Test
    void publicKeyIsOpenAndNullWithoutKeys() throws Exception {
        when(sender.publicKey()).thenReturn("BPk");
        mvc.perform(get("/api/v1/push/public-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicKey").value("BPk"));
        when(sender.publicKey()).thenReturn(null);
        mvc.perform(get("/api/v1/push/public-key"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.publicKey").value(Matchers.nullValue()));
    }

    @Test
    void subscribeNeedsLoginAndReturnsCreatedOrNoContent() throws Exception {
        String body = "{\"endpoint\":\"https://fcm.googleapis.com/x\"}";
        mvc.perform(
                        post("/api/v1/push/subscriptions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
        mvc.perform(
                        post("/api/v1/push/subscriptions")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isCreated());
        mvc.perform(
                        delete("/api/v1/push/subscriptions")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isNoContent());
        verify(service).subscribe(eq(7L), any());
        verify(service).unsubscribe(eq(7L), any());
    }
}
