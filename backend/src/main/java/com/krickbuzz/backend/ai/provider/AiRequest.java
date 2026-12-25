package com.krickbuzz.backend.ai.provider;

import org.springframework.ai.tool.ToolCallback;

/** Separates trusted capability instructions from task data. */
public record AiRequest(String system, String user, ToolCallback[] tools, Purpose purpose) {
    public enum Purpose { COMMENTARY, ASK, MODERATION, OTHER }

    /** Creates a request without model tools for commentary and moderation. */
    public AiRequest(String system, String user) { this(system, user, null, Purpose.OTHER); }

    /** Creates a request with the selected capability for safe diagnostics. */
    public AiRequest(String system, String user, Purpose purpose) { this(system, user, null, purpose); }

    /** Creates a tool-enabled request without changing existing callers. */
    public AiRequest(String system, String user, ToolCallback[] tools) { this(system, user, tools, Purpose.OTHER); }

    /** Rejects empty instructions or data before a provider call. */
    public AiRequest {
        if (system == null || system.isBlank() || user == null || user.isBlank())
            throw new IllegalArgumentException("AI request requires system instructions and task data");
        if (purpose == null) throw new IllegalArgumentException("AI request requires a purpose");
    }
}
