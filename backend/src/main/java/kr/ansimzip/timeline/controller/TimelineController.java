package kr.ansimzip.timeline.controller;

import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.common.error.*;
import kr.ansimzip.common.error.FieldErrorDto.Reason;
import kr.ansimzip.timeline.dto.TimelineResponse;
import kr.ansimzip.timeline.service.TimelineService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/timeline")
public class TimelineController {
    private final TimelineService service;

    public TimelineController(TimelineService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<TimelineResponse> get(
            @CurrentUser(required = false) Long userId,
            @RequestParam(required = false) String phase,
            @RequestParam(required = false) Boolean foreigner) {
        if (!"DURING".equals(phase))
            throw ApiException.invalid(
                    "phase", phase == null ? Reason.REQUIRED : Reason.INVALID_FORMAT);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(service.during(userId));
    }
}
