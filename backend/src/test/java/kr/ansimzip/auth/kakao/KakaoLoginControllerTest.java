package kr.ansimzip.auth.kakao;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.OffsetDateTime;
import kr.ansimzip.auth.SessionUser;
import kr.ansimzip.auth.controller.KakaoLoginController;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.auth.service.AuthService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(KakaoLoginController.class)
class KakaoLoginControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean KakaoSettings settings;
    @MockitoBean KakaoLoginState states;
    @MockitoBean KakaoClient kakao;
    @MockitoBean AuthService auth;

    @Test
    void 키없으면_실패주소로복귀하고_로그인요청을만들지않음() throws Exception {
        mvc.perform(get("/api/v1/auth/kakao/login"))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl(KakaoLoginController.FAILED));
        verifyNoInteractions(states, kakao, auth);
    }

    @Test
    void 카카오인가주소에_state_고정콜백_REST키만_전달() throws Exception {
        when(settings.ready()).thenReturn(true);
        when(settings.clientId()).thenReturn("public-client");
        when(settings.redirectUri()).thenReturn("http://localhost/api/v1/auth/kakao/callback");
        when(states.begin(any(), any())).thenReturn("random-state");
        mvc.perform(get("/api/v1/auth/kakao/login").param("redirect", "/schedule"))
                .andExpect(status().isFound())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(
                        result -> {
                            String url = result.getResponse().getHeader("Location");
                            assertTrue(url.startsWith("https://kauth.kakao.com/oauth/authorize?"));
                            assertTrue(url.contains("state=random-state"));
                            assertFalse(url.contains("secret"));
                        });
    }

    @Test
    void 누락위조state는_제공자에요청하지않음() throws Exception {
        mvc.perform(get("/api/v1/auth/kakao/callback").param("code", "code"))
                .andExpect(redirectedUrl(KakaoLoginController.FAILED));
        verifyNoInteractions(kakao, auth);
    }

    @Test
    void 취소는_state만소비하고_가입하지않음() throws Exception {
        when(states.consume(any(), eq("state"))).thenReturn("/schedule");
        mvc.perform(
                        get("/api/v1/auth/kakao/callback")
                                .param("state", "state")
                                .param("error", "access_denied"))
                .andExpect(redirectedUrl(KakaoLoginController.FAILED));
        verifyNoInteractions(kakao, auth);
    }

    @Test
    void 성공은_세션ID를교체하고_검증된회원으로복귀() throws Exception {
        when(settings.ready()).thenReturn(true);
        when(states.consume(any(), eq("state"))).thenReturn("/schedule");
        when(kakao.identify("code")).thenReturn(123L);
        User u = User.dev("test", OffsetDateTime.now());
        ReflectionTestUtils.setField(u, "id", 55L);
        when(auth.kakaoLogin(123)).thenReturn(u);
        MockHttpSession session = new MockHttpSession();
        String old = session.getId();
        mvc.perform(
                        get("/api/v1/auth/kakao/callback")
                                .session(session)
                                .param("state", "state")
                                .param("code", "code"))
                .andExpect(redirectedUrl("/schedule"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(result -> assertEquals(55L, SessionUser.get(result.getRequest())));
        assertNotEquals(old, session.getId());
    }

    @Test
    void 토큰교환실패시_민감응답없이_공통실패복귀() throws Exception {
        when(settings.ready()).thenReturn(true);
        when(states.consume(any(), eq("state"))).thenReturn("/schedule");
        when(kakao.identify(anyString())).thenThrow(new IllegalStateException("secret-response"));
        mvc.perform(
                        get("/api/v1/auth/kakao/callback")
                                .param("state", "state")
                                .param("code", "code"))
                .andExpect(redirectedUrl(KakaoLoginController.FAILED))
                .andExpect(content().string(""));
        verifyNoInteractions(auth);
    }
}
