package kr.ansimzip.timeline;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import kr.ansimzip.timeline.controller.TimelineController;
import kr.ansimzip.timeline.service.TimelineService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TimelineController.class)
class TimelineControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean TimelineService service;

    @Test
    void visitorReadIsAllowedAndNeverPubliclyCached() throws Exception {
        mvc.perform(get("/api/v1/timeline?phase=DURING&foreigner=true"))
                .andExpect(status().isOk())
                .andExpect(
                        header().string(
                                        "Cache-Control",
                                        org.hamcrest.Matchers.containsString("no-store")));
        verify(service).read(null, "DURING", true);
    }

    @Test
    void onlySessionOwnerIsRead() throws Exception {
        var session = new MockHttpSession();
        session.setAttribute("ansimzip.userId", 7L);
        mvc.perform(get("/api/v1/timeline?phase=DURING&userId=999").session(session))
                .andExpect(status().isOk());
        verify(service).read(7L, "DURING", false);
    }

    @Test
    void allPhasesAndOmittedPhaseAreRead() throws Exception {
        mvc.perform(get("/api/v1/timeline")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/timeline?phase=BEFORE")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/timeline?phase=AFTER&foreigner=false")).andExpect(status().isOk());
        mvc.perform(get("/api/v1/timeline?phase=AFTER")).andExpect(status().isOk());
        // foreigner 생략은 내국인으로 본다.
        verify(service).read(null, null, false);
        verify(service).read(null, "BEFORE", false);
        verify(service, times(2)).read(null, "AFTER", false);
    }

    @Test
    void unknownPhaseAndBadBooleanAreExplicitErrors() throws Exception {
        for (String query :
                new String[] {
                    "?phase=wrong",
                    "?phase=after",
                    "?phase=",
                    "?phase=DURING&foreigner=wrong",
                    "?foreigner=1",
                    "?foreigner=yes",
                    "?foreigner=TRUE"
                })
            mvc.perform(get("/api/v1/timeline" + query))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(service);
    }
}
