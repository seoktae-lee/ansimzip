package kr.ansimzip.easy.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ansimzip.easy.dto.EasyTextMode;
import kr.ansimzip.easy.dto.EasyTextResponse;
import kr.ansimzip.easy.service.EasyTextQuota;
import kr.ansimzip.easy.service.EasyTextService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(EasyTextController.class)
class EasyTextControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean EasyTextService service;
    @MockitoBean EasyTextQuota quota;

    MockHttpSession session() {
        var session = new MockHttpSession();
        session.setAttribute("ansimzip.userId", 7L);
        return session;
    }

    @Test
    void 로그인하면_API_md_8_10_모양으로_응답한다() throws Exception {
        given(service.convert(7L, EasyTextMode.INTERPRET, "갱신 거절을 통지합니다", "en"))
                .willReturn(
                        new EasyTextResponse(EasyTextMode.INTERPRET, "They will not renew.", 9));

        mvc.perform(
                        post("/api/v1/easy-texts")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"mode\":\"INTERPRET\",\"text\":\" 갱신 거절을 통지합니다 \",\"language\":\"en\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store, private"))
                .andExpect(jsonPath("$.mode").value("INTERPRET"))
                .andExpect(jsonPath("$.result").value("They will not renew."))
                .andExpect(jsonPath("$.remainingToday").value(9));
    }

    @Test
    void 언어가_없으면_한국어() throws Exception {
        given(service.convert(7L, EasyTextMode.REPHRASE, "글", "ko"))
                .willReturn(new EasyTextResponse(EasyTextMode.REPHRASE, "결과", 3));

        mvc.perform(
                        post("/api/v1/easy-texts")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"mode\":\"REPHRASE\",\"text\":\"글\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingToday").value(3));
    }

    @Test
    void 로그인하지_않으면_401_AUTH_REQUIRED() throws Exception {
        mvc.perform(
                        post("/api/v1/easy-texts")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"mode\":\"INTERPRET\",\"text\":\"글\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        mvc.perform(get("/api/v1/easy-texts/usage")).andExpect(status().isUnauthorized());
        verify(service, never()).convert(anyLong(), any(), any(), any());
    }

    @Test
    void 이백자를_넘으면_TEXT_TOO_LONG() throws Exception {
        mvc.perform(
                        post("/api/v1/easy-texts")
                                .session(session())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"mode\":\"INTERPRET\",\"text\":\""
                                                + "가".repeat(201)
                                                + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TEXT_TOO_LONG"));
    }

    @Test
    void 빈_글_모르는_모드_모르는_언어는_VALIDATION_FAILED() throws Exception {
        String[][] cases = {
            {"{\"mode\":\"INTERPRET\",\"text\":\"   \"}", "text", "REQUIRED"},
            {"{\"mode\":\"TRANSLATE\",\"text\":\"글\"}", "mode", "INVALID_FORMAT"},
            {"{\"text\":\"글\"}", "mode", "REQUIRED"},
            {
                "{\"mode\":\"INTERPRET\",\"text\":\"글\",\"language\":\"fr\"}",
                "language",
                "INVALID_FORMAT"
            }
        };
        for (String[] c : cases) {
            mvc.perform(
                            post("/api/v1/easy-texts")
                                    .session(session())
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(c[0]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors[0].field").value(c[1]))
                    .andExpect(jsonPath("$.errors[0].reason").value(c[2]));
        }
    }

    @Test
    void 오늘_남은_횟수() throws Exception {
        given(quota.dailyPerUser()).willReturn(10);
        given(quota.remaining(7L)).willReturn(4);

        mvc.perform(get("/api/v1/easy-texts/usage").session(session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyLimit").value(10))
                .andExpect(jsonPath("$.remainingToday").value(4));
    }
}
