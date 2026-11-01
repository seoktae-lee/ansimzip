package kr.ansimzip.check.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.OffsetDateTime;
import kr.ansimzip.check.dto.BusinessStatusResponse;
import kr.ansimzip.check.dto.BusinessStatusResponse.Status;
import kr.ansimzip.check.service.NtsBusinessClient;
import kr.ansimzip.common.error.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(BusinessStatusController.class)
class BusinessStatusControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean NtsBusinessClient client;

    @Test
    void 비로그인도_기존명세본문과_noStore로조회() throws Exception {
        when(client.lookup("0000000000"))
                .thenReturn(
                        new BusinessStatusResponse(
                                "0000000000",
                                Status.NOT_REGISTERED,
                                null,
                                OffsetDateTime.parse("2026-11-01T10:00:00+09:00")));
        mvc.perform(
                        post("/api/v1/business-status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"businessNumber\":\"0000000000\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(jsonPath("$.status").value("NOT_REGISTERED"))
                .andExpect(jsonPath("$.businessNumber").value("0000000000"))
                .andExpect(jsonPath("$.checkedAt").value("2026-11-01T10:00:00+09:00"));
    }

    @Test
    void 누락_공백_숫자아닌값_10자리밖은400이고호출안함() throws Exception {
        for (String json :
                new String[] {
                    "{}",
                    "{\"businessNumber\":null}",
                    "{\"businessNumber\":\"\"}",
                    "{\"businessNumber\":\"123-45-67890\"}",
                    "{\"businessNumber\":\"123456789\"}",
                    "{\"businessNumber\":\"abcdefghij\"}"
                })
            mvc.perform(
                            post("/api/v1/business-status")
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(json))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                    .andExpect(jsonPath("$.errors[0].field").value("businessNumber"));
        verifyNoInteractions(client);
    }

    @Test
    void 외부실패와시간초과는_공통problem응답() throws Exception {
        when(client.lookup(anyString())).thenThrow(new ApiException(ErrorCode.EXTERNAL_API_FAILED));
        mvc.perform(
                        post("/api/v1/business-status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"businessNumber\":\"0000000000\"}"))
                .andExpect(status().isBadGateway())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("EXTERNAL_API_FAILED"));
        reset(client);
        when(client.lookup(anyString()))
                .thenThrow(new ApiException(ErrorCode.EXTERNAL_API_TIMEOUT));
        mvc.perform(
                        post("/api/v1/business-status")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"businessNumber\":\"0000000000\"}"))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.code").value("EXTERNAL_API_TIMEOUT"));
    }
}
