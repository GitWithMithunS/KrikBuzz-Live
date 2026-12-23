package com.krickbuzz.backend.prediction.service;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import com.krickbuzz.backend.match.service.MatchService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Settles predictions after a committed over and retries missed work periodically. */
@Component
public class PredictionReconciler {
    private static final Logger log = LoggerFactory.getLogger(PredictionReconciler.class);
    private final PredictionService predictions;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(Thread.ofVirtual().factory());
    private final AtomicBoolean requested = new AtomicBoolean();
    private final AtomicBoolean running = new AtomicBoolean();

    public PredictionReconciler(PredictionService predictions) { this.predictions = predictions; }

    /** Queues settlement after the match has committed an over-ending ball. */
    @EventListener
    public void onOverFinished(MatchService.OverFinished event) { queueReconciliation(); }

    /** Recovers outcomes missed during a process crash or transient database failure. */
    @Scheduled(fixedDelayString = "${prediction.reconcile.period-ms:10000}", initialDelayString = "${prediction.reconcile.period-ms:10000}")
    public void scheduledReconciliation() { queueReconciliation(); }

    /** Coalesces repeated event and scheduled triggers into one worker task. */
    private void queueReconciliation() {
        requested.set(true);
        if (!running.compareAndSet(false, true)) return;
        try {
            worker.execute(() -> {
                try {
                    while (requested.getAndSet(false)) predictions.reconcileOpen();
                } catch (RuntimeException error) {
                    log.warn("Prediction reconciliation failed; periodic retry will resume", error);
                } finally {
                    running.set(false);
                    if (requested.get() && !worker.isShutdown()) queueReconciliation();
                }
            });
        } catch (RejectedExecutionException error) {
            running.set(false);
        }
    }

    /** Stops the settlement worker during application shutdown. */
    @PreDestroy
    public void shutdown() { worker.shutdown(); }
}
