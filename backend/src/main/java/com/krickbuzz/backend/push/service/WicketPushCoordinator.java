package com.krickbuzz.backend.push.service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import com.krickbuzz.backend.match.service.MatchService;
import com.krickbuzz.backend.push.entity.PushDeliveryCursor;
import com.krickbuzz.backend.push.entity.PushSubscription;
import com.krickbuzz.backend.push.repository.PushDeliveryCursorRepository;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

/** Scans committed deliveries off the simulator thread and pushes wicket alerts. */
@Component
public class WicketPushCoordinator {
    private static final Logger log = LoggerFactory.getLogger(WicketPushCoordinator.class);
    private static final String MATCH_ID = "demo";
    private final MatchService matches;
    private final PushSubscriptionService subscriptions;
    private final PushDeliveryCursorRepository cursors;
    private final PushSender sender;
    private final ObjectMapper json;
    private final MeterRegistry metrics;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(Thread.ofVirtual().factory());
    private final ExecutorService sends = Executors.newFixedThreadPool(8, Thread.ofVirtual().factory());
    private final AtomicBoolean requested = new AtomicBoolean();
    private final AtomicBoolean running = new AtomicBoolean();

    public WicketPushCoordinator(MatchService matches, PushSubscriptionService subscriptions,
                                 PushDeliveryCursorRepository cursors, PushSender sender,
                                 ObjectMapper json, MeterRegistry metrics) {
        this.matches = matches;
        this.subscriptions = subscriptions;
        this.cursors = cursors;
        this.sender = sender;
        this.json = json;
        this.metrics = metrics;
    }

    /** Wakes the worker after a ball is safely stored. */
    @EventListener
    public void onBall(MatchService.BallCommitted event) { if (MATCH_ID.equals(event.matchId())) queue(); }

    /** Resumes a missed event after restart or a transient scan failure. */
    @Scheduled(fixedDelayString = "${push.scan-ms:10000}", initialDelayString = "${push.scan-ms:10000}")
    public void scheduledScan() { queue(); }

    /** Coalesces many deliveries into one serial database scan. */
    private void queue() {
        if (!sender.enabled()) return;
        requested.set(true);
        if (!running.compareAndSet(false, true)) return;
        try {
            worker.execute(() -> {
                try {
                    while (requested.getAndSet(false)) scan();
                } catch (RuntimeException error) {
                    log.warn("Wicket push scan failed; scheduled retry will resume", error);
                } finally {
                    running.set(false);
                    if (requested.get() && !worker.isShutdown()) queue();
                }
            });
        } catch (RejectedExecutionException error) {
            running.set(false);
        }
    }

    /** Processes every committed ball once, sending notifications only for wickets. */
    void scan() {
        long highWater;
        try { highWater = matches.highWater(MATCH_ID); }
        catch (MatchService.MatchNotFound ignored) { return; }
        PushDeliveryCursor cursor = cursors.findById(MATCH_ID).orElse(null);
        if (cursor == null) {
            cursors.save(new PushDeliveryCursor(MATCH_ID, highWater));
            return;
        }
        List<PushSubscription> listeners = subscriptions.all();
        if (listeners.isEmpty()) {
            cursor.setLastSeq(highWater);
            cursors.save(cursor);
            return;
        }
        while (cursor.getLastSeq() < highWater) {
            List<Map<String, Object>> batch = matches.ballRange(MATCH_ID, cursor.getLastSeq(), highWater, 256);
            if (batch.isEmpty()) break;
            for (Map<String, Object> ball : batch) {
                if (Boolean.TRUE.equals(ball.get("wicket"))) deliver(ball, listeners);
                cursor.setLastSeq(((Number) ball.get("seq")).longValue());
                cursors.save(cursor);
            }
        }
    }

    /** Fans one stored wicket out to subscribed browsers without delaying the match. */
    private void deliver(Map<String, Object> ball, List<PushSubscription> listeners) {
        try {
            @SuppressWarnings("unchecked") Map<String, Object> score = (Map<String, Object>) ball.get("score");
            String payload = json.writeValueAsString(Map.of(
                    "title", "Wicket! " + score.get("runs") + "/" + score.get("wickets"),
                    "body", "Innings " + ball.get("innings") + " · Over " + (((Number) ball.get("over")).intValue() + 1),
                    "matchId", MATCH_ID, "seq", ball.get("seq"), "cycle", ball.get("cycle")));
            var tasks = listeners.stream().<java.util.concurrent.Callable<Void>>map(listener -> () -> {
                PushSender.Result result = sender.send(listener, payload);
                metrics.counter("push.wicket.delivery", "result", result.name().toLowerCase()).increment();
                if (result == PushSender.Result.EXPIRED) subscriptions.removeExpired(listener.getEndpointHash());
                return null;
            }).toList();
            for (var result : sends.invokeAll(tasks)) result.get();
        } catch (Exception error) {
            log.warn("Wicket push delivery batch failed", error);
        }
    }

    /** Stops the background workers during shutdown. */
    @PreDestroy
    public void shutdown() { worker.shutdownNow(); sends.shutdownNow(); }
}
