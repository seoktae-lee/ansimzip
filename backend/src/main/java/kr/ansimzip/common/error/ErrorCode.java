package kr.ansimzip.common.error;

import java.util.Locale;
import org.springframework.http.HttpStatus;

/**
 * docs/API.md 11장의 에러 코드 전체. 화면은 problem+json 의 {@code code} 로만 분기하므로 이름을 바꾸면 프론트가 깨진다.
 *
 * <p>job 전용 코드(HTTP 응답으로 나가지 않고 {@code GET /jobs/{id}} 의 {@code error.code} 로만 나가는 것)도 여기 둔다. 각
 * 도메인이 common 을 고치지 않고 쓰게 하려는 것.
 */
public enum ErrorCode {
    VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "입력값을 확인해 주세요"),
    TEXT_TOO_LONG(HttpStatus.BAD_REQUEST, "글이 너무 길어요"),
    REGISTRY_NOT_PDF(HttpStatus.BAD_REQUEST, "PDF 파일이 아니에요"),
    FILE_TOO_LARGE(HttpStatus.CONTENT_TOO_LARGE, "파일이 너무 커요"),
    AUTH_REQUIRED(HttpStatus.UNAUTHORIZED, "로그인이 필요해요"),
    SCHEDULE_CHANGED(HttpStatus.CONFLICT, "일정이 다른 화면에서 변경됐어요"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "접근할 수 없어요"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "찾을 수 없어요"),
    JOB_NOT_FOUND(HttpStatus.NOT_FOUND, "작업을 찾을 수 없어요"),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "요청이 너무 많아요"),
    AI_QUOTA_EXCEEDED(HttpStatus.TOO_MANY_REQUESTS, "오늘 서비스 전체 AI 사용량이 다 찼어요"),
    EXTERNAL_API_FAILED(HttpStatus.BAD_GATEWAY, "외부 기관 서버가 응답하지 않아요"),
    EXTERNAL_API_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "외부 기관 서버 응답이 늦어요"),
    LLM_FAILED(HttpStatus.BAD_GATEWAY, "AI 응답을 받지 못했어요"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "서버 오류"),

    // job 전용
    REGISTRY_NOT_REGISTRY(null, "등기부가 아닌 PDF"),
    REGISTRY_NO_TEXT(null, "글자가 없는 PDF(스캔 이미지)"),
    REGISTRY_PARSE_FAILED(null, "등기부를 읽지 못함"),
    EXTRACTION_FAILED(null, "일정 추출 실패"),
    CLAUSE_CHECK_FAILED(null, "특약 대조 실패");

    private static final String TYPE_BASE = "https://ansimzip.kr/problems/";

    private final HttpStatus status;
    private final String title;

    ErrorCode(HttpStatus status, String title) {
        this.status = status;
        this.title = title;
    }

    public HttpStatus status() {
        return status;
    }

    public String title() {
        return title;
    }

    public boolean isJobOnly() {
        return status == null;
    }

    /** {@code REGISTRY_NOT_PDF} → {@code https://ansimzip.kr/problems/registry-not-pdf} */
    public String type() {
        return TYPE_BASE + name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}
