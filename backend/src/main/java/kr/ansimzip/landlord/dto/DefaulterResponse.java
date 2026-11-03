package kr.ansimzip.landlord.dto;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import kr.ansimzip.landlord.domain.DefaulterMatch;

/** {@code GET /defaulters} 응답 (API.md 8-8). */
public record DefaulterResponse(
        DefaulterMatch match, LocalDate baseDate, OffsetDateTime checkedAt, List<Item> items) {

    public record Item(String name, boolean isCorporation, Integer age, String region) {}
}
