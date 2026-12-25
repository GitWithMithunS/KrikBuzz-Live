package com.krickbuzz.backend.ai;

import com.krickbuzz.backend.ai.provider.AiProvider;
import com.krickbuzz.backend.ai.provider.AiProviderException;
import com.krickbuzz.backend.ai.provider.AiRequest;
import com.krickbuzz.backend.ai.service.AiRouter;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

class AiRouterTest {
    @Test
    void retriesTransientFailureOnceThenUsesFallback() {
        AtomicInteger primaryCalls = new AtomicInteger();
        AiProvider primary = provider("gemini", prompt -> {
            primaryCalls.incrementAndGet();
            throw new AiProviderException(true, new RuntimeException("temporary"));
        });
        AiRouter router = router(primary, provider("groq", prompt -> "fallback"), 3);
        assertEquals("fallback", router.complete(new AiRequest("system", "prompt")));
        assertEquals(2, primaryCalls.get());
    }

    @Test
    void doesNotRetryAuthenticationFailure() {
        AtomicInteger calls = new AtomicInteger();
        AiProvider primary = provider("gemini", prompt -> {
            calls.incrementAndGet();
            throw new AiProviderException(false, new RuntimeException("401"));
        });
        assertEquals("fallback", router(primary, provider("groq", prompt -> "fallback"), 3)
                .complete(new AiRequest("system", "prompt")));
        assertEquals(1, calls.get());
    }

    @Test
    void opensIndependentCircuit() {
        AtomicInteger primaryCalls = new AtomicInteger();
        AtomicInteger fallbackCalls = new AtomicInteger();
        AiProvider primary = provider("gemini", prompt -> {
            primaryCalls.incrementAndGet();
            throw new AiProviderException(false, new RuntimeException("failed"));
        });
        AiProvider fallback = provider("groq", prompt -> { fallbackCalls.incrementAndGet(); return "ok"; });
        AiRouter router = router(primary, fallback, 1);
        assertEquals("ok", router.complete(new AiRequest("system", "a")));
        assertEquals("ok", router.complete(new AiRequest("system", "b")));
        assertEquals(1, primaryCalls.get());
        assertEquals(2, fallbackCalls.get());
    }

    /** Does not immediately retry a provider that has rejected the request for quota. */
    @Test void rateLimitFallsBackWithoutImmediateRetry() {
        AiProviderException classified = new AiProviderException(
                new RuntimeException("wrapper", new RuntimeException("HTTP 429 quota exceeded")));
        assertEquals(AiProviderException.Category.RATE_LIMIT, classified.category());
        assertFalse(classified.causeTypes().contains("quota exceeded"));
        AtomicInteger primaryCalls = new AtomicInteger();
        AiProvider primary = provider("gemini", prompt -> {
            primaryCalls.incrementAndGet();
            throw new AiProviderException(new RuntimeException("wrapper", new RuntimeException("HTTP 429 quota exceeded")));
        });
        assertEquals("fallback", router(primary, provider("groq", prompt -> "fallback"), 3)
                .complete(new AiRequest("system", "prompt", AiRequest.Purpose.ASK)));
        assertEquals(1, primaryCalls.get());
    }

    /** Counts failed provider requests rather than both attempts as circuit failures. */
    @Test void transientRetryDoesNotOpenCircuitEarly() {
        AtomicInteger primaryCalls = new AtomicInteger();
        AiProvider primary = provider("gemini", prompt -> {
            primaryCalls.incrementAndGet();
            throw new AiProviderException(true, new RuntimeException("temporary"));
        });
        AiRouter router = router(primary, provider("groq", prompt -> "fallback"), 3);
        router.complete(new AiRequest("system", "first"));
        router.complete(new AiRequest("system", "second"));
        assertEquals(4, primaryCalls.get());
    }

    private AiRouter router(AiProvider primary, AiProvider fallback, int threshold) {
        return new AiRouter(primary, fallback, true, threshold, Duration.ofMinutes(1), new SimpleMeterRegistry());
    }

    private AiProvider provider(String name, java.util.function.Function<AiRequest, String> fn) {
        return new AiProvider() {
            public String name() { return name; }
            public String complete(AiRequest request) { return fn.apply(request); }
        };
    }
}
