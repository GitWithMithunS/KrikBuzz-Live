package com.krickbuzz.backend.ai.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.fail;

import java.time.Duration;
import com.krickbuzz.backend.ai.provider.AiProvider;
import com.krickbuzz.backend.ai.provider.AiProviderException;
import com.krickbuzz.backend.ai.provider.AiRequest;
import org.junit.jupiter.api.Test;

/** Opt-in live checks; the normal Maven test suite never calls paid providers. */
class LiveAiProviderSmokeIT {
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(10);
    private final AiConfiguration configuration = new AiConfiguration();

    /** Checks that the configured Gemini model returns a nonempty response. */
    @Test void geminiResponds() {
        String key = requiredKey("GEMINI_API_KEY");
        String model = model("GEMINI_MODEL", "gemini-3.5-flash-lite");
        check("Gemini", configuration.geminiProvider(key, model, CONNECT_TIMEOUT, RESPONSE_TIMEOUT));
    }

    /** Checks that the configured Groq model returns a nonempty response. */
    @Test void groqResponds() {
        String key = requiredKey("GROQ_API_KEY");
        String model = model("GROQ_MODEL", "openai/gpt-oss-120b");
        check("Groq", configuration.groqProvider(key, model, CONNECT_TIMEOUT, RESPONSE_TIMEOUT));
    }

    /** Requires an environment key without displaying its value. */
    private String requiredKey(String name) {
        String key = System.getenv(name);
        assertFalse(key == null || key.isBlank(), name + " is unavailable to this Maven process");
        return key;
    }

    /** Uses the configured model or the application's documented default. */
    private String model(String name, String fallback) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? fallback : value;
    }

    /** Calls one provider directly, without router fallback or a database. */
    private void check(String name, AiProvider provider) {
        try {
            String answer = provider.complete(new AiRequest(
                    "You are checking an AI connection. Answer the user briefly in plain text.",
                    "Say hello to Krickbuzz Live."));
            assertFalse(answer.isBlank(), name + " returned an empty response");
        } catch (AiProviderException error) {
            fail(name + " failed: " + safeReason(error));
        }
    }

    /** Reports a useful failure class without echoing provider data or credentials. */
    private String safeReason(AiProviderException error) {
        Throwable cause = error.getCause();
        String classes = "";
        for (int depth = 0; cause != null && depth < 8; depth++, cause = cause.getCause()) {
            String message = String.valueOf(cause.getMessage()).toLowerCase();
            if (message.contains("401") || message.contains("403") || message.contains("api key"))
                return "authentication or key rejected";
            if (message.contains("429")) return "rate limited";
            if (message.contains("404")) return "model or endpoint unavailable";
            if (message.contains("400")) return "invalid request";
            if (message.contains("timeout") || message.contains("timed out")) return "request timed out";
            classes += (classes.isEmpty() ? "" : " -> ") + cause.getClass().getSimpleName();
        }
        return classes.isEmpty() ? "provider error" : classes;
    }
}
