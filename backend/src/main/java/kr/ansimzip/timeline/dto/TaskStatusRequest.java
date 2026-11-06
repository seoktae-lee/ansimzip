package kr.ansimzip.timeline.dto;

import jakarta.validation.constraints.NotNull;
import kr.ansimzip.timeline.domain.TaskStatus;

public record TaskStatusRequest(@NotNull TaskStatus status, String doneDate) {}
