package com.krickbuzz.backend.ai.service;

import com.krickbuzz.backend.ai.exception.AiUnavailableException;
import com.krickbuzz.backend.ai.provider.AiProvider;
import com.krickbuzz.backend.ai.provider.AiProviderException;
import com.krickbuzz.backend.ai.provider.AiRequest;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import io.micrometer.core.instrument.MeterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AiRouter {
    private static final Logger log = LoggerFactory.getLogger(AiRouter.class);
    private final AiProvider primary;
    private final AiProvider fallback;
    private final boolean fallbackEnabled;
    private final int failureThreshold;
    private final long openNanos;
    private final MeterRegistry metrics;
    private final Map<String, Circuit> circuits = new ConcurrentHashMap<>();

    public AiRouter(AiProvider primary, AiProvider fallback, boolean fallbackEnabled,
                    int failureThreshold, Duration openDuration, MeterRegistry metrics) {
        this.primary = primary;
        this.fallback = fallback;
        this.fallbackEnabled = fallbackEnabled;
        this.failureThreshold = failureThreshold;
        this.openNanos = openDuration.toNanos();
        this.metrics = metrics;
    }

    /** Tries the primary provider, then the configured fallback. */
    public String complete(AiRequest request) {
        String answer = tryProvider(primary, request);
        if (answer != null) return answer;
        if (fallbackEnabled) {
            metrics.counter("ai.fallback", "provider", fallback.name()).increment();
            answer = tryProvider(fallback, request);
            if (answer != null) return answer;
        }
        throw new AiUnavailableException("AI providers unavailable");
    }

    /** Applies one retry, latency metrics, and a provider-specific circuit. */
    private String tryProvider(AiProvider provider, AiRequest request) {
        Circuit circuit = circuits.computeIfAbs
        ent(provider.name(), ignored -> new Circuit());
        if (!circuit.allow()) {
            log.debug("AI provider {} circuit is open for {}", provider.name(), request.purpose());
            return null;
        }
        AiProviderException lastFailure = null;
        int attempts = 0;
        for (int attempt = 0; attempt < 2; attempt++) {
            attempts++;
            long start = System.nanoTime();
            try {
                String result = provider.complete(request);
                circuit.success();
                return result;
            } catch (AiProviderException error) {
                lastFailure = error;
                metrics.counter("ai.provider.failure", "provider", provider.name(),
                        "purpose", request.purpose().name(), "category", error.category().name()).increment();
                if (!error.isRetryable()) break;
            } catch (RuntimeException error) {
                lastFailure = new AiProviderException(error);
                metrics.counter("ai.provider.failure", "provider", provider.name(),
                        "purpose", request.purpose().name(), "category", lastFailure.category().name()).increment();
                break;
            } finally {
                metrics.timer("ai.provider.latency", "provider", provider.name())
                        .record(System.nanoTime() - start, java.util.concurrent.TimeUnit.NANOSECONDS);
            }
        }
        if (lastFailure != null) {
            log.warn("AI provider {} failed purpose={} category={} status={} code={} causes={} attempts={}",
                    provider.name(), request.purpose(), lastFailure.category(), lastFailure.statusCode(),
                    lastFailure.providerCode(), lastFailure.causeTypes(), attempts);
            if (circuit.failure()) log.warn("AI provider {} circuit opened after repeated failures", provider.name());
        }
        return null;
    }

    private final class Circuit {
        private int failures;
        private long openUntil;

        /** Allows calls after the circuit's open interval expires. */
        synchronized boolean allow() {
            if (openUntil == 0) return true;
            if (System.nanoTime() < openUntil) return false;
            openUntil = 0;
            failures = 0;
            return true;
        }

        /** Resets the provider circuit after a successful call. */
        synchronized void success() { failures = 0; openUntil = 0; }

        /** Opens the provider circuit after repeated failures. */
        synchronized boolean failure() {
            if (openUntil != 0 && System.nanoTime() < openUntil) return false;
            if (++failures >= failureThreshold) {
                openUntil = System.nanoTime() + openNanos;
                return true;
            }
            return false;
        }
    }
}
