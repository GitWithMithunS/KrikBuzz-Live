package com.krickbuzz.backend.common.dto;

import java.time.Instant;
import java.util.Map;

/** Consistent error payload for REST and security failures. */
public record ApiError(Error error, Instant timestamp) {
    public record Error(String code, String message, Map<String, String> details) {}

    /** Builds an error payload stamped at response time. */
    public static ApiError of(String code, String message) {
        return new ApiError(new Error(code, message, null), Instant.now());
    }
}
