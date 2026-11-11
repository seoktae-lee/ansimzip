package kr.ansimzip.timeline.controller;

import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.job.dto.JobAcceptedResponse;
import kr.ansimzip.common.ratelimit.RateLimiter;
import kr.ansimzip.timeline.service.ScheduleExtractionService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1/schedule-extractions")
public class ScheduleExtractionController {
    private final ScheduleExtractionService service;
    private final RateLimiter limiter;

    public ScheduleExtractionController(ScheduleExtractionService service, RateLimiter limiter) {
        this.service = service;
        this.limiter = limiter;
    }

    @PostMapping
    public ResponseEntity<JobAcceptedResponse> post(
            @CurrentUser Long owner, @RequestBody JsonNode body) {
        if (body == null || !body.isObject() || !body.path("text").isString())
            throw ApiException.invalid("text", FieldErrorDto.Reason.REQUIRED);
        String text = body.path("text").asString();
        if (text.length() > 3000) throw new ApiException(ErrorCode.TEXT_TOO_LONG);
        if (text.isBlank()) throw ApiException.invalid("text", FieldErrorDto.Reason.REQUIRED);
        limiter.check(RateLimiter.LLM, "user:" + owner);
        return ResponseEntity.accepted()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(JobAcceptedResponse.pending(service.submit(owner, text)));
    }
}
