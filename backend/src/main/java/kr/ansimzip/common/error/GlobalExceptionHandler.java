package kr.ansimzip.common.error;

import jakarta.validation.ConstraintViolation;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.TypeMismatchException;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DatabindException;

/**
 * 모든 실패를 RFC 9457 {@code application/problem+json} + {@code code} + {@code errors} 로 맞춘다 (API.md
 * 2-3).
 *
 * <p>Spring 이 직접 만드는 오류(404, 405, 업로드 크기 초과 …)도 {@link #handleExceptionInternal} 에서 {@code code} 를
 * 붙인다. 화면이 {@code code} 하나로만 분기하기 때문에 {@code code} 없는 실패 응답이 나가면 안 된다.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApi(ApiException e) {
        if (e.getCode().status().is5xxServerError()) {
            log.warn("{}: {}", e.getCode(), e.getMessage(), e.getCause());
        }
        return problem(e.getCode(), e.getMessage(), e.getErrors());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnknown(Exception e) {
        log.error("처리하지 못한 예외", e);
        return problem(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.title(), List.of());
    }

    // ---- 입력 검증 ----

    /** {@code @Valid @RequestBody} 실패 */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        List<FieldErrorDto> errors =
                ex.getBindingResult().getFieldErrors().stream()
                        .map(fe -> new FieldErrorDto(fe.getField(), reasonOf(fe)))
                        .toList();
        return validationFailed(errors);
    }

    /** {@code @RequestParam @Size(...)} 처럼 메서드 파라미터에 붙은 제약 실패 */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        List<FieldErrorDto> errors = new ArrayList<>();
        ex.getParameterValidationResults()
                .forEach(
                        result -> {
                            String name = result.getMethodParameter().getParameterName();
                            for (MessageSourceResolvable error : result.getResolvableErrors()) {
                                String field =
                                        error instanceof FieldError fe ? fe.getField() : name;
                                ConstraintViolation<?> violation =
                                        unwrapViolation(
                                                () ->
                                                        result.unwrap(
                                                                error, ConstraintViolation.class));
                                errors.add(
                                        new FieldErrorDto(
                                                field,
                                                reasonOf(
                                                        error.getCodes(),
                                                        result.getArgument(),
                                                        violation)));
                            }
                        });
        return validationFailed(errors);
    }

    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(
            MissingServletRequestParameterException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        return validationFailed(List.of(new FieldErrorDto(ex.getParameterName(), Reason.REQUIRED)));
    }

    /** {@code ?page=abc} 처럼 타입이 안 맞는 파라미터 */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(
            TypeMismatchException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        String field = ex.getPropertyName() != null ? ex.getPropertyName() : "";
        return validationFailed(List.of(new FieldErrorDto(field, Reason.INVALID_FORMAT)));
    }

    /** JSON 이 깨졌거나, 날짜·enum 처럼 형식이 틀린 값 */
    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
            HttpMessageNotReadableException ex,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        List<FieldErrorDto> errors = new ArrayList<>();
        if (ex.getCause() instanceof DatabindException de && !de.getPath().isEmpty()) {
            String field =
                    de.getPath().stream()
                            .map(JacksonException.Reference::getPropertyName)
                            .filter(n -> n != null)
                            .collect(Collectors.joining("."));
            if (!field.isEmpty()) {
                errors.add(new FieldErrorDto(field, Reason.INVALID_FORMAT));
            }
        }
        return validationFailed(errors);
    }

    // ---- Spring 이 만든 나머지 오류에 code 붙이기 ----

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex,
            Object body,
            HttpHeaders headers,
            HttpStatusCode statusCode,
            WebRequest request) {
        ResponseEntity<Object> response =
                super.handleExceptionInternal(ex, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail pd) {
            Map<String, Object> props = pd.getProperties();
            if (props == null || !props.containsKey("code")) {
                ErrorCode code = codeForStatus(statusCode);
                pd.setType(URI.create(code.type()));
                pd.setProperty("code", code.name());
                pd.setProperty("errors", List.of());
            }
        }
        return response;
    }

    private static ErrorCode codeForStatus(HttpStatusCode status) {
        return switch (status.value()) {
            case 401 -> ErrorCode.AUTH_REQUIRED;
            case 403 -> ErrorCode.FORBIDDEN;
            case 404 -> ErrorCode.NOT_FOUND;
            case 413 -> ErrorCode.FILE_TOO_LARGE;
            // 405·406·415 등은 화면이 아니라 호출 코드의 실수다. 별도 코드를 늘리지 않고 입력 오류로 묶는다.
            default ->
                    status.is4xxClientError()
                            ? ErrorCode.VALIDATION_FAILED
                            : ErrorCode.INTERNAL_ERROR;
        };
    }

    // ---- 공통 ----

    private ResponseEntity<Object> validationFailed(List<FieldErrorDto> errors) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(
                        body(
                                ErrorCode.VALIDATION_FAILED,
                                ErrorCode.VALIDATION_FAILED.title(),
                                errors));
    }

    private static ResponseEntity<ProblemDetail> problem(
            ErrorCode code, String detail, List<FieldErrorDto> errors) {
        return ResponseEntity.status(code.status())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(body(code, detail, errors));
    }

    private static ProblemDetail body(ErrorCode code, String detail, List<FieldErrorDto> errors) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(code.status(), detail);
        pd.setType(URI.create(code.type()));
        pd.setTitle(code.title());
        pd.setProperty("code", code.name());
        pd.setProperty("errors", errors);
        return pd;
    }

    private static Reason reasonOf(FieldError fe) {
        ConstraintViolation<?> violation =
                unwrapViolation(() -> fe.unwrap(ConstraintViolation.class));
        return reasonOf(fe.getCodes(), fe.getRejectedValue(), violation);
    }

    /**
     * Bean Validation 제약 이름 → API.md 2-3 의 {@code reason}. 코드 배열의 마지막이 제약의 짧은 이름(NotBlank, Size
     * …)이다.
     */
    static Reason reasonOf(String[] codes, Object value, ConstraintViolation<?> violation) {
        String constraint = codes == null || codes.length == 0 ? "" : codes[codes.length - 1];
        return switch (constraint) {
            case "NotNull", "NotBlank", "NotEmpty" -> Reason.REQUIRED;
            case "Size", "Length" ->
                    isOverMax(value, violation) ? Reason.TOO_LONG : Reason.OUT_OF_RANGE;
            case "Min",
                    "Max",
                    "DecimalMin",
                    "DecimalMax",
                    "Positive",
                    "PositiveOrZero",
                    "Negative",
                    "NegativeOrZero",
                    "Range",
                    "Future",
                    "FutureOrPresent",
                    "Past",
                    "PastOrPresent" ->
                    Reason.OUT_OF_RANGE;
            default -> Reason.INVALID_FORMAT;
        };
    }

    private static boolean isOverMax(Object value, ConstraintViolation<?> violation) {
        if (violation == null) {
            return true;
        }
        Object max = violation.getConstraintDescriptor().getAttributes().get("max");
        int length =
                switch (value) {
                    case CharSequence s -> s.length();
                    case Collection<?> c -> c.size();
                    case Map<?, ?> m -> m.size();
                    case null, default -> -1;
                };
        return max instanceof Integer m && length > m;
    }

    private static ConstraintViolation<?> unwrapViolation(Supplier<ConstraintViolation<?>> unwrap) {
        try {
            return unwrap.get();
        } catch (RuntimeException e) {
            return null;
        }
    }
}
