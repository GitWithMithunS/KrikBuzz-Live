package com.krickbuzz.backend.ai.provider;

import com.google.genai.errors.ApiException;
import com.openai.errors.OpenAIServiceException;
import java.util.Locale;
import java.util.regex.Pattern;

public class AiProviderException extends RuntimeException {
    public enum Category { AUTH, INVALID_REQUEST, MODEL_NOT_FOUND, RATE_LIMIT, TIMEOUT, SERVER, NETWORK, UNKNOWN }
    private final boolean transientFailure;
    private final boolean retryable;
    private final Category category;

    public AiProviderException(boolean transientFailure, Throwable cause) {
        super(cause);
        this.transientFailure = transientFailure;
        this.retryable = transientFailure;
        this.category = Category.UNKNOWN;
    }

    /** Classifies nested SDK errors without exposing exception messages to logs. */
    public AiProviderException(Throwable cause) {
        super(cause);
        this.category = classify(cause);
        this.transientFailure = category != Category.AUTH && category != Category.INVALID_REQUEST
                && category != Category.MODEL_NOT_FOUND;
        this.retryable = transientFailure && category != Category.RATE_LIMIT;
    }

    /** Reports whether a failure can recover without changing configuration. */
    public boolean isTransientFailure() { return transientFailure; }

    /** Avoids immediately retrying a quota or rate-limit rejection. */
    public boolean isRetryable() { return retryable; }

    /** Supplies a safe failure category for logs and metrics. */
    public Category category() { return category; }

    /** Returns a numeric provider status without logging the response body. */
    public int statusCode() {
        for (Throwable current = getCause(); current != null; current = current.getCause()) {
            if (current instanceof ApiException google) return google.code();
            if (current instanceof OpenAIServiceException openAi) return openAi.statusCode();
        }
        return 0;
    }

    /** Returns only a short provider error code, never its detailed message. */
    public String providerCode() {
        for (Throwable current = getCause(); current != null; current = current.getCause()) {
            String code = null;
            if (current instanceof ApiException google) code = google.status();
            if (current instanceof OpenAIServiceException openAi) code = openAi.code().orElse("");
            if (code != null && code.matches("[A-Za-z0-9_-]{1,60}")) return code;
        }
        return "none";
    }

    /** Lists exception class names, never messages or request contents. */
    public String causeTypes() {
        StringBuilder names = new StringBuilder();
        Throwable current = getCause();
        for (int depth = 0; current != null && depth < 6; depth++, current = current.getCause()) {
            if (!names.isEmpty()) names.append('>');
            names.append(current.getClass().getSimpleName());
        }
        return names.toString();
    }

    /** Finds an HTTP or transport category anywhere in the provider's cause chain. */
    private static Category classify(Throwable cause) {
        for (int depth = 0; cause != null && depth < 8; depth++, cause = cause.getCause()) {
            int status = cause instanceof ApiException google ? google.code()
                    : cause instanceof OpenAIServiceException openAi ? openAi.statusCode() : 0;
            if (status == 429) return Category.RATE_LIMIT;
            if (status == 401 || status == 403) return Category.AUTH;
            if (status == 404) return Category.MODEL_NOT_FOUND;
            if (status == 400 || status == 422) return Category.INVALID_REQUEST;
            if (status >= 500) return Category.SERVER;
            String type = cause.getClass().getSimpleName().toLowerCase(Locale.ROOT);
            String detail = String.valueOf(cause.getMessage()).toLowerCase(Locale.ROOT);
            if (type.contains("ratelimit") || hasCode(detail, "429") || detail.contains("resource_exhausted")
                    || detail.contains("quota exceeded")) return Category.RATE_LIMIT;
            if (type.contains("authentication") || type.contains("permissiondenied") || hasCode(detail, "401")
                    || hasCode(detail, "403") || detail.contains("invalid api key")) return Category.AUTH;
            if (type.contains("notfound") || hasCode(detail, "404")) return Category.MODEL_NOT_FOUND;
            if (type.contains("badrequest") || type.contains("invalidargument") || hasCode(detail, "400"))
                return Category.INVALID_REQUEST;
            if (type.contains("timeout") || detail.contains("timed out") || detail.contains("deadline exceeded"))
                return Category.TIMEOUT;
            if (type.contains("serverexception") || hasCode(detail, "500") || hasCode(detail, "502")
                    || hasCode(detail, "503") || hasCode(detail, "504")) return Category.SERVER;
            if (cause instanceof java.io.IOException) return Category.NETWORK;
        }
        return Category.UNKNOWN;
    }

    /** Recognizes an HTTP status without treating a longer numeric value as that status. */
    private static boolean hasCode(String message, String code) {
        return Pattern.compile("(?<!\\d)" + code + "(?!\\d)").matcher(message).find();
    }
}
