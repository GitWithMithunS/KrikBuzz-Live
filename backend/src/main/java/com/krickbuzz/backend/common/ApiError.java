package com.krickbuzz.backend.common;

import java.time.Instant;
import java.util.Map;

public record ApiError(Error error, Instant timestamp) {
    public record Error(String code, String message, Map<String, String> details) {}

    public static ApiError of(String code, String message) {
        return new ApiError(new Error(code, message, null), Instant.now());
    }
}
