package kr.ansimzip.landlord.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import kr.ansimzip.landlord.domain.DefaulterMatch;
import kr.ansimzip.landlord.dto.DefaulterResponse;
import kr.ansimzip.landlord.service.DefaulterService;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DefaulterController.class)
@ExtendWith(OutputCaptureExtension.class)
class DefaulterControllerTest {

    private static final OffsetDateTime CHECKED_AT =
            OffsetDateTime.parse("2026-10-29T14:03:00+09:00");

    @Autowired MockMvc mvc;
    @MockitoBean DefaulterService defaulterService;

    @Test
    void 로그인_없이_API_md_8_8_모양으로_응답한다() throws Exception {
        given(defaulterService.check("홍길동"))
                .willReturn(
                        new DefaulterResponse(
                                DefaulterMatch.MATCHED,
                                LocalDate.of(2026, 2, 28),
                                CHECKED_AT,
                                List.of(
                                        new DefaulterResponse.Item(
                                                "홍길동", false, 54, "서울특별시 은평구 불광동"))));

        mvc.perform(get("/api/v1/defaulters").param("name", "홍길동"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match").value("MATCHED"))
                .andExpect(jsonPath("$.baseDate").value("2026-02-28"))
                .andExpect(jsonPath("$.checkedAt").value("2026-10-29T14:03:00+09:00"))
                .andExpect(jsonPath("$.items[0].name").value("홍길동"))
                .andExpect(jsonPath("$.items[0].isCorporation").value(false))
                .andExpect(jsonPath("$.items[0].age").value(54))
                .andExpect(jsonPath("$.items[0].region").value("서울특별시 은평구 불광동"));
    }

    @Test
    void 장애도_200이고_빈_값의_키를_유지한다() throws Exception {
        given(defaulterService.check("홍길동"))
                .willReturn(
                        new DefaulterResponse(
                                DefaulterMatch.UNAVAILABLE, null, CHECKED_AT, List.of()));

        mvc.perform(get("/api/v1/defaulters").param("name", "홍길동"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.match").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.baseDate").value(nullValue()))
                .andExpect(jsonPath("$.items").value(empty()));
    }

    @Test
    void 이름이_없으면_VALIDATION_FAILED() throws Exception {
        mvc.perform(get("/api/v1/defaulters"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].reason").value("REQUIRED"));
    }

    @Test
    void 이름이_공백뿐이면_VALIDATION_FAILED() throws Exception {
        mvc.perform(get("/api/v1/defaulters").param("name", "   "))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].reason").value("REQUIRED"));
    }

    @Test
    void 이름을_디코딩하지_못해도_400이고_이름을_로그에_남기지_않는다(CapturedOutput output) throws Exception {
        String name = "ABCDUMMYNAME";

        mvc.perform(
                        servletContext ->
                                new MockHttpServletRequest(
                                        servletContext, "GET", "/api/v1/defaulters") {
                                    @Override
                                    public String[] getParameterValues(String key) {
                                        // Tomcat 은 실패 메시지에 입력값을 넣는다
                                        throw new InvalidParameterException(
                                                "Parameter [name] with value ["
                                                        + name
                                                        + "] has been ignored");
                                    }
                                })
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("name"))
                .andExpect(jsonPath("$.errors[0].reason").value("INVALID_FORMAT"))
                .andExpect(content().string(not(containsString(name))));

        assertThat(output.getAll()).doesNotContain(name);
    }
}
