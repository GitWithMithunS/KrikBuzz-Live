package com.krickbuzz.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** Validated account login input. */
public record LoginRequest(@NotBlank String email, @NotBlank String password) {}
