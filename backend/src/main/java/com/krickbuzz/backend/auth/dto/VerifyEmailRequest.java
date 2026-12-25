package com.krickbuzz.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** Single-use token received through the fan's email inbox. */
public record VerifyEmailRequest(@NotBlank String token) {}
