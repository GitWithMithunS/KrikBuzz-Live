package com.krickbuzz.backend.prediction.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Validated target innings, zero-based over, and approved run bucket. */
public record PredictionRequest(
        @NotNull @Min(1) @Max(2) Integer innings,
        @NotNull @Min(0) Integer over,
        @NotBlank @Pattern(regexp = "0-5|6-10|11\\+") String bucket) {}
