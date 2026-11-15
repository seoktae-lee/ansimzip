package kr.ansimzip.clause.controller;

import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.clause.service.ClauseCheckService;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.job.dto.JobAcceptedResponse;
import kr.ansimzip.common.ratelimit.RateLimiter;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1/clause-checks")
public class ClauseCheckController {
    /** 브라우저·Java 문자열의 UTF-16 코드 단위 기준 */
    static final int MAX_LENGTH = 3000;

    private final ClauseCheckService service;
    private final RateLimiter limiter;

    public ClauseCheckController(ClauseCheckService service, RateLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
    }

    @PostMapping
    public ResponseEntity<JobAcceptedResponse> post(
            @CurrentUser Long owner, @RequestBody JsonNode body) {
        if (body == null || !body.isObject() || !body.path("contractClauseText").isString())
            throw ApiException.invalid("contractClauseText", FieldErrorDto.Reason.REQUIRED);
        String text = body.path("contractClauseText").asString();
        if (text.isBlank())
            throw ApiException.invalid("contractClauseText", FieldErrorDto.Reason.REQUIRED);
        // 3,000자까지 자르거나 일부만 보내지 않는다.
        if (text.length() > MAX_LENGTH) throw new ApiException(ErrorCode.TEXT_TOO_LONG);
        // 유효성 실패는 호출 횟수를 쓰지 않는다.
        limiter.check(RateLimiter.LLM, "user:" + owner);
        return ResponseEntity.accepted()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(JobAcceptedResponse.pending(service.submit(owner, text)));
    }
}
