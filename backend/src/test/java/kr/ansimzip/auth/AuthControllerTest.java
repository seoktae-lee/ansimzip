package kr.ansimzip.auth;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import kr.ansimzip.auth.controller.AuthController;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(AuthController.class)
class AuthControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean AuthService authService;

    @Test
    void 비로그인으로_me를_부르면_401_AUTH_REQUIRED() throws Exception {
        mvc.perform(get("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
    }

    @Test
    void 로그인하면_me는_API_md_8_1_모양() throws Exception {
        User user = User.dev("석태", OffsetDateTime.of(2026, 11, 2, 1, 0, 0, 0, ZoneOffset.UTC));
        ReflectionTestUtils.setField(user, "id", 12L);
        given(authService.me(12L)).willReturn(user);

        MockHttpSession session = new MockHttpSession();
        session.setAttribute(SessionUser.USER_ID, 12L);

        mvc.perform(get("/api/v1/me").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(12))
                .andExpect(jsonPath("$.nickname").value("석태"))
                .andExpect(jsonPath("$.isForeigner").value(false))
                .andExpect(jsonPath("$.language").value("ko"))
                .andExpect(jsonPath("$.notificationEnabled").value(true))
                .andExpect(jsonPath("$.onboardedAt").value(nullValue()))
                // UTC 로 저장돼 있어도 +09:00 으로 나간다
                .andExpect(jsonPath("$.createdAt").value("2026-11-02T10:00:00+09:00"));
    }
}
