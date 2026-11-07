package kr.ansimzip.check.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record BusinessStatusRequest(
        @NotBlank @Pattern(regexp = "[0-9]{10}") String businessNumber) {}
