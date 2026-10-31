package kr.ansimzip.timeline.dto;

import java.time.OffsetDateTime;
import java.util.List;

public record ManualScheduleResponse(
        long revision,
        String today,
        OffsetDateTime updatedAt,
        String downPaymentDate,
        String downPaymentTime,
        String balanceDate,
        String brokerFeeDate,
        String registryCheckDate,
        List<ManualScheduleRequest.Extra> extras,
        Boundary contract,
        Boundary balance,
        List<Item> events) {
    public record Boundary(String date, Long dDay) {}

    public record Flag(String code) {}

    public record Item(
            String id,
            String eventType,
            String source,
            String title,
            String date,
            String time,
            long dDay,
            Flag flag) {}
}
