package kr.ansimzip.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import kr.ansimzip.auth.domain.User;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.ErrorCode;
import kr.ansimzip.user.controller.UserController;
import kr.ansimzip.user.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(UserController.class)
class UserControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean UserService userService;

    static MockHttpSession login(long userId) {
        MockHttpSession session = new MockHttpSession();
        // SessionUser.USER_ID 는 auth 패키지 전용이라 같은 문자열을 쓴다
        session.setAttribute("ansimzip.userId", userId);
        return session;
    }

    @Test
    void 비로그인이면_PATCH와_DELETE_모두_401() throws Exception {
        mvc.perform(patch("/api/v1/me").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        mvc.perform(delete("/api/v1/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        verify(userService, never()).delete(any(Long.class));
    }

    @Test
    void PATCH는_GET_me와_같은_본문을_돌려준다() throws Exception {
        User user = User.dev("동규", OffsetDateTime.of(2026, 11, 2, 1, 0, 0, 0, ZoneOffset.UTC));
        ReflectionTestUtils.setField(user, "id", 7L);
        given(userService.update(eq(7L), any())).willReturn(user);

        mvc.perform(
                        patch("/api/v1/me")
                                .session(login(7))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"nickname\":\"동규\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.nickname").value("동규"))
                .andExpect(jsonPath("$.language").value("ko"))
                .andExpect(jsonPath("$.createdAt").value("2026-11-02T10:00:00+09:00"));
    }

    @Test
    void 깨진_JSON은_400_VALIDATION_FAILED() throws Exception {
        mvc.perform(
                        patch("/api/v1/me")
                                .session(login(7))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{nickname"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void 탈퇴하면_204이고_지금_세션이_끝난다() throws Exception {
        MockHttpSession session = login(7);

        mvc.perform(delete("/api/v1/me").session(session)).andExpect(status().isNoContent());

        verify(userService).delete(7L);
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void 회원_삭제가_실패하면_세션을_지우지_않는다() throws Exception {
        willThrow(new ApiException(ErrorCode.INTERNAL_ERROR)).given(userService).delete(7L);
        MockHttpSession session = login(7);

        mvc.perform(delete("/api/v1/me").session(session))
                .andExpect(status().isInternalServerError());

        // DB 보다 세션을 먼저 지우면 "로그아웃만 되고 탈퇴는 안 된" 상태가 된다 (구글로그인_API.md 3장)
        assertThat(session.isInvalid()).isFalse();
    }
}
