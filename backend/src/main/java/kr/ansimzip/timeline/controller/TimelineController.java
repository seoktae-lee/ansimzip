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
            @RequestParam(required = false) String foreigner) {
        if (phase != null && !TimelineService.PHASES.contains(phase))
            throw ApiException.invalid("phase", Reason.INVALID_FORMAT);
        // Boolean 바인딩은 on·yes·1도 받으므로 true·false만 직접 허용한다. 생략은 내국인.
        if (foreigner != null && !foreigner.equals("true") && !foreigner.equals("false"))
            throw ApiException.invalid("foreigner", Reason.INVALID_FORMAT);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(service.read(userId, phase, "true".equals(foreigner)));
    }
}
