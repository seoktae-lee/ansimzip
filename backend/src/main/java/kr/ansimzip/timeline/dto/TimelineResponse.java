package kr.ansimzip.timeline.dto;

import java.util.List;
import kr.ansimzip.timeline.domain.*;
import kr.ansimzip.timeline.dto.ManualScheduleResponse.*;

public record TimelineResponse(
        String today,
        String currentPhase,
        String phase,
        int doneCount,
        int totalCount,
        Next nextTask,
        List<Task> tasks,
        List<Item> events,
        Boundary contract,
        Boundary balance) {
    public record Next(TaskCode taskCode, String phase, Long dDay) {}

    public record Task(
            TaskCode taskCode,
            int order,
            TaskStatus status,
            boolean isApplicable,
            String dueDate,
            Long dDay,
            String deadline,
            String effectiveAt,
            Long registryCheckId) {}
}
