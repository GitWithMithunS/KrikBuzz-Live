package com.krickbuzz.backend.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/** Match question and optional stored-cycle selector. */
public record AskRequest(@NotBlank @Size(max = 200) String question, @Positive Integer cycle) {}
