package kr.ansimzip.common.error;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.TestController.class)
@Import(GlobalExceptionHandlerTest.TestController.class)
class GlobalExceptionHandlerTest {

    @Autowired MockMvc mvc;

    @RestController
    static class TestController {

        @GetMapping("/test/api-exception")
        void apiException() {
            throw new ApiException(ErrorCode.JOB_NOT_FOUND);
        }

        @GetMapping("/test/boom")
        void boom() {
            throw new IllegalStateException("내부 메시지는 밖으로 나가면 안 된다");
        }

        @PostMapping("/test/body")
        void body(@Valid @RequestBody Body body) {}

        @GetMapping("/test/param")
        void param(
                @RequestParam @Size(min = 2, max = 5) String keyword,
                @RequestParam(defaultValue = "1") @Min(1) int page) {}

        record Body(@NotNull Long deposit, @NotBlank @Size(max = 3) String title, LocalDate date) {}
    }

    @Test
    void ApiException은_problem_json에_code를_담는다() throws Exception {
        mvc.perform(get("/test/api-exception"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("JOB_NOT_FOUND"))
                .andExpect(jsonPath("$.type").value("https://ansimzip.kr/problems/job-not-found"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.instance").value("/test/api-exception"))
                .andExpect(jsonPath("$.errors").isEmpty());
    }

    @Test
    void 예상못한_예외는_500_INTERNAL_ERROR이고_메시지를_숨긴다() throws Exception {
        mvc.perform(get("/test/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("서버 오류"));
    }

    @Test
    void 본문_검증_실패는_칸별_reason을_준다() throws Exception {
        mvc.perform(
                        post("/test/body")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"title\":\"너무긴제목\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[?(@.field=='deposit')].reason").value("REQUIRED"))
                .andExpect(jsonPath("$.errors[?(@.field=='title')].reason").value("TOO_LONG"));
    }

    @Test
    void 날짜_형식이_틀리면_그_칸이_INVALID_FORMAT() throws Exception {
        mvc.perform(
                        post("/test/body")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"deposit\":1,\"title\":\"a\",\"date\":\"2026/11/06\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[0].field").value("date"))
                .andExpect(jsonPath("$.errors[0].reason").value("INVALID_FORMAT"));
    }

    @Test
    void 깨진_JSON도_VALIDATION_FAILED() throws Exception {
        mvc.perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void 파라미터_제약_실패() throws Exception {
        mvc.perform(get("/test/param").param("keyword", "가").param("page", "0"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors[?(@.field=='keyword')].reason").value("OUT_OF_RANGE"))
                .andExpect(jsonPath("$.errors[?(@.field=='page')].reason").value("OUT_OF_RANGE"));
    }

    @Test
    void 파라미터가_너무_길면_TOO_LONG() throws Exception {
        mvc.perform(get("/test/param").param("keyword", "가나다라마바"))
                .andExpect(jsonPath("$.errors[0].reason").value("TOO_LONG"));
    }

    @Test
    void 필수_파라미터가_없으면_REQUIRED() throws Exception {
        mvc.perform(get("/test/param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("keyword"))
                .andExpect(jsonPath("$.errors[0].reason").value("REQUIRED"));
    }

    @Test
    void 타입이_틀린_파라미터는_INVALID_FORMAT() throws Exception {
        mvc.perform(get("/test/param").param("keyword", "이문로").param("page", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("page"))
                .andExpect(jsonPath("$.errors[0].reason").value("INVALID_FORMAT"));
    }

    @Test
    void 없는_경로도_code가_붙는다() throws Exception {
        mvc.perform(get("/test/nothing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void 지원하지_않는_메서드도_code가_붙는다() throws Exception {
        mvc.perform(post("/test/api-exception"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }
}
