package kr.ansimzip.timeline.dto;

import java.time.OffsetDateTime;
import kr.ansimzip.timeline.domain.*;

public record TaskStatusResponse(TaskCode taskCode, TaskStatus status, OffsetDateTime updatedAt) {}
