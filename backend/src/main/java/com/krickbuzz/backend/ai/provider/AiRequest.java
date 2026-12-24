package com.krickbuzz.backend.ai.provider;

/** Separates trusted capability instructions from task data. */
public record AiRequest(String system, String user) {
    /** Rejects empty instructions or data before a provider call. */
    public AiRequest {
        if (system == null || system.isBlank() || user == null || user.isBlank())
            throw new IllegalArgumentException("AI request requires system instructions and task data");
    }
}
