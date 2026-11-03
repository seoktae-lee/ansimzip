package kr.ansimzip.landlord.controller;

import jakarta.validation.constraints.NotBlank;
import kr.ansimzip.common.error.ApiException;
import kr.ansimzip.common.error.FieldErrorDto;
import kr.ansimzip.common.error.GlobalExceptionHandler;
import kr.ansimzip.landlord.dto.DefaulterResponse;
import kr.ansimzip.landlord.service.DefaulterService;
import org.apache.tomcat.util.http.InvalidParameterException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 계약 전 집주인 이름 공개 명단 조회 (API.md 8-8). 로그인 없이 된다. */
@RestController
@RequestMapping("/api/v1/defaulters")
public class DefaulterController {

    private final DefaulterService defaulterService;
    private final GlobalExceptionHandler errors;

    public DefaulterController(DefaulterService defaulterService, GlobalExceptionHandler errors) {
        this.defaulterService = defaulterService;
        this.errors = errors;
    }

    @GetMapping
    public DefaulterResponse check(@RequestParam @NotBlank String name) {
        return defaulterService.check(name);
    }

    /** Tomcat 은 디코딩에 실패한 값을 예외 메시지에 넣는다. 전역 처리로 넘기면 ERROR 로그에 이름이 남으므로 여기서 끝낸다 (API.md 8-8) */
    @ExceptionHandler(InvalidParameterException.class)
    ResponseEntity<ProblemDetail> handleUndecodableName() {
        return errors.handleApi(ApiException.invalid("name", FieldErrorDto.Reason.INVALID_FORMAT));
    }
}
