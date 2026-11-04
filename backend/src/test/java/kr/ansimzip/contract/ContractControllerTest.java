package kr.ansimzip.contract;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import kr.ansimzip.contract.controller.ContractController;
import kr.ansimzip.contract.dto.ContractResponse;
import kr.ansimzip.contract.service.ContractService;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ContractController.class)
class ContractControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean ContractService service;

    static final ContractResponse EMPTY =
            new ContractResponse(
                    null, null, null, null, null, null, null, null, null, null, null, null, null,
                    "BEFORE", null);

    MockHttpSession session() {
        var session = new MockHttpSession();
        session.setAttribute("ansimzip.userId", 7L);
        return session;
    }

    @Test
    void visitorsAreRejectedBeforeService() throws Exception {
        mvc.perform(get("/api/v1/contracts/current"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        mvc.perform(
                        patch("/api/v1/contracts/current")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"deposit\":1}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(service);
    }

    @Test
    void sessionOwnerReadsAndPatchesWithoutCaching() throws Exception {
        when(service.get(7L)).thenReturn(EMPTY);
        when(service.patch(eq(7L), any())).thenReturn(EMPTY);
        mvc.perform(get("/api/v1/contracts/current").session(session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentPhase").value("BEFORE"))
                .andExpect(jsonPath("$.deposit").value(Matchers.nullValue()))
                .andExpect(header().string("Cache-Control", Matchers.containsString("no-store")));
        mvc.perform(
                        patch("/api/v1/contracts/current")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"monthlyRent\":null}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", Matchers.containsString("private")));
        verify(service)
                .patch(eq(7L), argThat(n -> n.has("monthlyRent") && n.get("monthlyRent").isNull()));
    }

    @Test
    void malformedJsonIsValidationError() throws Exception {
        mvc.perform(
                        patch("/api/v1/contracts/current")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"deposit\":"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(service);
    }
}
