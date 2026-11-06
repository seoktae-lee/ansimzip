package kr.ansimzip.registry;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.util.List;
import kr.ansimzip.registry.controller.RegistryCheckController;
import kr.ansimzip.registry.domain.OwnerNameMatch;
import kr.ansimzip.registry.domain.RegistryCheckPurpose;
import kr.ansimzip.registry.dto.OwnerMatchResponse;
import kr.ansimzip.registry.service.RegistryCheckService;
import kr.ansimzip.registry.service.RegistryCheckStore;
import kr.ansimzip.registry.service.RegistryJudge;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** 로그인 규칙 (API.md 8-7): 계약 전 올리기만 비로그인 가능, 잔금 전 · 전입 다음 날과 결과 조회는 로그인 필요. */
@WebMvcTest(RegistryCheckController.class)
class RegistryCheckControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean RegistryCheckService service;
    @MockitoBean RegistryCheckStore store;

    static final MockMultipartFile PDF =
            new MockMultipartFile(
                    "file",
                    "a.pdf",
                    "application/pdf",
                    "%PDF-1.7 fake".getBytes(StandardCharsets.US_ASCII));

    MockHttpSession session() {
        var session = new MockHttpSession();
        session.setAttribute("ansimzip.userId", 7L);
        return session;
    }

    @Test
    void 잔금_전_확인은_로그인이_필요하다() throws Exception {
        mvc.perform(
                        multipart("/api/v1/registry-checks")
                                .file(PDF)
                                .param("purpose", "BEFORE_BALANCE"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("AUTH_REQUIRED"));
        verifyNoInteractions(service);
    }

    @Test
    void 로그인하면_잔금_전_확인은_이름_없이_받는다() throws Exception {
        when(service.submit(any(), any(), eq(7L))).thenReturn("job-1");

        mvc.perform(
                        multipart("/api/v1/registry-checks")
                                .file(PDF)
                                .param("purpose", "AFTER_MOVE_IN")
                                .session(session()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.jobId").value("job-1"));
        verify(service)
                .submit(
                        any(),
                        eq(
                                new RegistryJudge.Input(
                                        RegistryCheckPurpose.AFTER_MOVE_IN,
                                        null,
                                        null,
                                        null,
                                        null)),
                        eq(7L));
    }

    @Test
    void 계약_전은_비로그인도_되지만_이름이_필요하다() throws Exception {
        mvc.perform(
                        multipart("/api/v1/registry-checks")
                                .file(PDF)
                                .param("purpose", "BEFORE_CONTRACT"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("landlordName"));
    }

    @Test
    void 결과_조회는_로그인이_필요하고_캐시하지_않는다() throws Exception {
        mvc.perform(get("/api/v1/registry-checks/41")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/registry-checks").param("purpose", "BEFORE_CONTRACT"))
                .andExpect(status().isUnauthorized());

        when(store.list(7L, RegistryCheckPurpose.BEFORE_CONTRACT)).thenReturn(List.of());
        mvc.perform(
                        get("/api/v1/registry-checks")
                                .param("purpose", "BEFORE_CONTRACT")
                                .session(session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(header().string("Cache-Control", Matchers.containsString("no-store")));
    }

    @Test
    void 집주인_이름_대조는_로그인이_필요하고_이름을_검사한다() throws Exception {
        mvc.perform(
                        post("/api/v1/registry-checks/owner-match")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"가나다\"}"))
                .andExpect(status().isUnauthorized());

        mvc.perform(
                        post("/api/v1/registry-checks/owner-match")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"  \"}")
                                .session(session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].reason").value("REQUIRED"));

        mvc.perform(
                        post("/api/v1/registry-checks/owner-match")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"" + "가".repeat(101) + "\"}")
                                .session(session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].reason").value("TOO_LONG"));
        verifyNoInteractions(store);
    }

    @Test
    void 집주인_이름_대조_결과를_캐시하지_않고_돌려준다() throws Exception {
        when(store.ownerMatch(7L, "가나다"))
                .thenReturn(
                        new OwnerMatchResponse(
                                OwnerNameMatch.MATCHED,
                                33L,
                                OffsetDateTime.parse("2026-10-18T14:00:00+09:00")));

        mvc.perform(
                        post("/api/v1/registry-checks/owner-match")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"name\":\"가나다\"}")
                                .session(session()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ownerNameMatch").value("MATCHED"))
                .andExpect(jsonPath("$.registryCheckId").value(33))
                .andExpect(jsonPath("$.issuedAt").value("2026-10-18T14:00:00+09:00"))
                .andExpect(header().string("Cache-Control", Matchers.containsString("no-store")));
    }

    @Test
    void 목적이_틀리면_400() throws Exception {
        mvc.perform(get("/api/v1/registry-checks").param("purpose", "NOPE").session(session()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("purpose"));
    }
}
