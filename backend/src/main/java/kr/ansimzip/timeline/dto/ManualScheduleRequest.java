package kr.ansimzip.timeline.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;

public record ManualScheduleRequest(
        @NotNull @PositiveOrZero Long revision,
        @JsonProperty(required = true) String downPaymentDate,
        @JsonProperty(required = true) String downPaymentTime,
        @JsonProperty(required = true) String balanceDate,
        @JsonProperty(required = true) String brokerFeeDate,
        @JsonProperty(required = true) String registryCheckDate,
        @NotNull @Size(max = 100) List<@NotNull @Valid Extra> extras) {
    public enum Kind {
        MOVE_IN,
        MOVE_IN_REPORT,
        FIXED_DATE,
        INTERIM_PAYMENT,
        CUSTOM
    }

    public record Extra(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9:_-]{1,100}") String id,
            @NotNull Kind kind,
            @NotBlank String title,
            @NotBlank String date,
            @JsonProperty(required = true) String time) {}
}
