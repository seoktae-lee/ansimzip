package kr.ansimzip.timeline.controller;

import jakarta.validation.Valid;
import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.timeline.domain.TaskCode;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.service.TaskStatusService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/tasks")
public class TaskStatusController {
    private final TaskStatusService service;

    public TaskStatusController(TaskStatusService service) {
        this.service = service;
    }

    @PutMapping("/{taskCode}/status")
    public TaskStatusResponse put(
            @CurrentUser Long userId,
            @PathVariable TaskCode taskCode,
            @Valid @RequestBody TaskStatusRequest body) {
        return service.put(userId, taskCode, body);
    }
}
