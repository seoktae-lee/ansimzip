package kr.ansimzip.timeline;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import kr.ansimzip.timeline.controller.ManualScheduleController;
import kr.ansimzip.timeline.service.ManualScheduleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ManualScheduleController.class)
class ManualScheduleControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean ManualScheduleService service;

    private MockHttpSession session() {
        var session = new MockHttpSession();
        session.setAttribute("ansimzip.userId", 7L);
        return session;
    }

    @Test
    void requiresSessionForReadAndWrite() throws Exception {
        mvc.perform(get("/api/v1/schedule/manual"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        mvc.perform(
                        put("/api/v1/schedule/manual")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{}"))
                .andExpect(status().is4xxClientError());
        verifyNoInteractions(service);
    }

    @Test
    void refusesMissingSnapshotFieldsAndMalformedExtra() throws Exception {
        mvc.perform(
                        put("/api/v1/schedule/manual")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"revision\":0,\"extras\":[]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(
                        put("/api/v1/schedule/manual")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
            {"revision":0,"downPaymentDate":null,"downPaymentTime":null,"balanceDate":null,"brokerFeeDate":null,"registryCheckDate":null,"extras":[null]}
            """))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void acceptsExplicitNullsAndUsesSessionOwner() throws Exception {
        mvc.perform(
                        put("/api/v1/schedule/manual")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        """
            {"revision":0,"downPaymentDate":null,"downPaymentTime":null,"balanceDate":null,"brokerFeeDate":null,"registryCheckDate":null,"extras":[]}
            """))
                .andExpect(status().isOk());
        verify(service).put(eq(7L), any());
    }
}
