package com.krickbuzz.backend.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Text submitted through the authenticated chat API. */
public record ChatRequest(@NotBlank @Size(max = 500) String text) {}
