package kr.ansimzip.check.controller;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import kr.ansimzip.check.service.BuildingLedgerClient;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BuildingLedgerController.class)
class BuildingLedgerControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean BuildingLedgerClient client;

    @Test
    void acceptsVisitorAndIsNotPubliclyCached() throws Exception {
        mvc.perform(get("/api/v1/building-ledgers?pnu=1168010600103160000&dong=101&ho=1204"))
                .andExpect(status().isOk())
                .andExpect(
                        header().string(
                                        "Cache-Control",
                                        org.hamcrest.Matchers.containsString("no-store")));
        verify(client).lookup("1168010600103160000", "101", "1204");
    }

    @Test
    void missingPnuIsValidationFailure() throws Exception {
        mvc.perform(get("/api/v1/building-ledgers"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(client);
    }
}
