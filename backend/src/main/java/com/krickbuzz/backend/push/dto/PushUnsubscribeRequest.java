package com.krickbuzz.backend.push.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Identifies the current browser subscription to remove. */
public record PushUnsubscribeRequest(@NotBlank @Size(max = 2048) String endpoint) {}
