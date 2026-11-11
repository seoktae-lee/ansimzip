package kr.ansimzip.auth.google;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import kr.ansimzip.auth.controller.GoogleLoginController;
import kr.ansimzip.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(GoogleLoginController.class)
class GoogleLoginControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean GoogleSettings settings;
    @MockitoBean GoogleLoginState states;
    @MockitoBean GoogleClient google;
    @MockitoBean AuthService auth;

    @Test
    void 키_미설정은_가짜_가입이나_외부_호출_없이_실패로_복귀한다() throws Exception {
        mvc.perform(get("/api/v1/auth/google/login"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", GoogleLoginController.FAILED))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"));
        verifyNoInteractions(states, google, auth);
    }

    @Test
    void state가_없으면_토큰_교환하지_않는다() throws Exception {
        mvc.perform(get("/api/v1/auth/google/callback").param("code", "untrusted"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", GoogleLoginController.FAILED));
        verifyNoInteractions(google, auth);
    }
}
