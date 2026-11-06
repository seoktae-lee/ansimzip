package kr.ansimzip.timeline.controller;

import jakarta.validation.Valid;
import kr.ansimzip.auth.CurrentUser;
import kr.ansimzip.timeline.dto.*;
import kr.ansimzip.timeline.service.ManualScheduleService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/schedule/manual")
public class ManualScheduleController {
    private final ManualScheduleService service;

    public ManualScheduleController(ManualScheduleService service) {
        this.service = service;
    }

    @GetMapping
    public ManualScheduleResponse get(@CurrentUser Long userId) {
        return service.get(userId);
    }

    @PutMapping
    public ManualScheduleResponse put(
            @CurrentUser Long userId, @Valid @RequestBody ManualScheduleRequest body) {
        return service.put(userId, body);
    }
}
