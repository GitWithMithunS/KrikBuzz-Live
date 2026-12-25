package com.krickbuzz.backend.ai.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import com.krickbuzz.backend.match.service.MatchService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

/** Reconciles committed deliveries and generates bounded asynchronous commentary. */
@Component
@ConditionalOnProperty(prefix = "ai.commentary", name = "enabled", havingValue = "true", matchIfMissing = true)
public class CommentaryCoordinator {
    private static final Logger log = LoggerFactory.getLogger(CommentaryCoordinator.class);
    private final CommentaryStore store;
    private final MatchService matches;
    private final AiServices ai;
    private final ExecutorService workers = Executors.newVirtualThreadPerTaskExecutor();
    private final Semaphore capacity = new Semaphore(4);

    public CommentaryCoordinator(CommentaryStore store, MatchService matches, AiServices ai) {
        this.store = store; this.matches = matches; this.ai = ai;
    }

    /** Finds missed balls and dispatches at most four provider calls off the simulator thread. */
    @Scheduled(fixedDelayString = "${ai.commentary.scan-ms:2000}", initialDelayString = "${ai.commentary.scan-ms:2000}")
    public void scan() {
        try {
            store.discover("demo");
            store.recover("demo", Instant.now().minusSeconds(120));
            for (long seq : store.pending("demo", 8)) {
                if (!capacity.tryAcquire()) break;
                workers.execute(() -> generate("demo", seq));
            }
        } catch (MatchService.MatchNotFound ignored) {
            // The simulator has not created the demo match identity yet.
        } catch (RuntimeException error) {
            log.warn("Commentary reconciliation failed; retrying on the next scan", error);
        }
    }

    /** Claims one job, builds facts from its stored ball, and writes a single result. */
    private void generate(String matchId, long seq) {
        try {
            if (!store.claim(matchId, seq)) return;
            List<Map<String, Object>> balls = matches.ballRange(matchId, seq - 1, seq, 1);
            if (balls.size() != 1) throw new IllegalStateException("Committed ball missing for commentary");
            AiServices.BallFacts facts = facts(matchId, seq, balls.getFirst());
            AiServices.CommentaryResult result;
            try { result = ai.commentary(facts).join(); }
            catch (RuntimeException error) {
                result = new AiServices.CommentaryResult(ai.templateCommentary(facts), "TEMPLATE");
            }
            store.complete(matchId, seq, result);
        } catch (RuntimeException error) {
            log.warn("Commentary job {} for match {} will be retried", seq, matchId, error);
        } finally { capacity.release(); }
    }

    /** Converts a committed delivery into structured facts for commentary. */
    private AiServices.BallFacts facts(String matchId, long seq, Map<String, Object> ball) {
        @SuppressWarnings("unchecked") Map<String, Object> extras = (Map<String, Object>) ball.get("extras");
        return new AiServices.BallFacts(matchId, seq,
                ((Number) ball.get("innings")).intValue(), ((Number) ball.get("over")).intValue(),
                ((Number) ball.get("ball")).intValue(), ((Number) ball.get("batterRuns")).intValue(),
                ((Number) extras.get("wide")).intValue(), ((Number) extras.get("noBall")).intValue(),
                ((Number) extras.get("bye")).intValue(), ((Number) extras.get("legBye")).intValue(),
                ((Number) extras.get("penalty")).intValue(), ((Number) ball.get("totalRuns")).intValue(),
                (Boolean) ball.get("wicket"), (String) ball.get("wicketKind"));
    }

    /** Stops provider workers during application shutdown. */
    @PreDestroy public void stop() { workers.shutdownNow(); }
}
