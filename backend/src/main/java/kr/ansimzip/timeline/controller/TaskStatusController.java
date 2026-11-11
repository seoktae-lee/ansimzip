package kr.ansimzip.timeline.controller;

import jakarta.validation.Valid;
import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.timeline.domain.TaskCode;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.service.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tasks")
public class TaskStatusController {
    private final TaskStatusService service;
    private final TimelineService timeline;

    public TaskStatusController(TaskStatusService service, TimelineService timeline) {
        this.service = service;
        this.timeline = timeline;
    }

    @PutMapping("/{taskCode}/status")
    public TaskStatusResponse put(
            @CurrentUser Long userId,
            @PathVariable TaskCode taskCode,
            @Valid @RequestBody TaskStatusRequest body) {
        return service.put(userId, taskCode, body);
    }

    /** 합친 뒤 GET /timeline 과 같은 본문(phase = 현재 단계). 저장이 끝난 뒤 따로 읽어야 합친 값이 보인다. */
    @PostMapping("/sync")
    public ResponseEntity<TimelineResponse> sync(
            @CurrentUser Long userId, @Valid @RequestBody TaskSyncRequest body) {
        service.sync(userId, body);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore().cachePrivate())
                .body(timeline.read(userId, null, false));
    }
}
