package kr.ansimzip.timeline.dto;

import java.util.List;

public record ScheduleExtractionResponse(boolean isEmpty, List<Candidate> candidates) {
    public record Candidate(
            String tempId, String eventType, String title, String date, String time, Flag flag) {}

    public record Flag(String code) {}
}
