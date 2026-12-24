package com.krickbuzz.backend.ai.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import com.krickbuzz.backend.ai.dto.CommentaryView;
import com.krickbuzz.backend.ai.dto.CommentaryResponse;
import com.krickbuzz.backend.ai.entity.AiMatchState;
import com.krickbuzz.backend.ai.entity.BallCommentary;
import com.krickbuzz.backend.ai.entity.CommentaryId;
import com.krickbuzz.backend.ai.repository.AiMatchStateRepository;
import com.krickbuzz.backend.ai.repository.BallCommentaryRepository;
import com.krickbuzz.backend.match.service.MatchService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** Owns durable commentary jobs and their completion sequence. */
@Service
public class CommentaryStore {
    public record CommentaryCommitted(String matchId, long eventSeq) {}
    private final AiMatchStateRepository states;
    private final BallCommentaryRepository jobs;
    private final MatchService matches;
    private final ApplicationEventPublisher events;

    public CommentaryStore(AiMatchStateRepository states, BallCommentaryRepository jobs,
                           MatchService matches, ApplicationEventPublisher events) {
        this.states = states; this.jobs = jobs; this.matches = matches; this.events = events;
    }

    /** Creates one pending job for each newly discovered committed ball. */
    @Transactional
    public int discover(String matchId) {
        long highWater = matches.highWater(matchId);
        states.ensure(matchId);
        AiMatchState state = states.lock(matchId).orElseThrow();
        List<Map<String, Object>> batch = matches.ballRange(matchId, state.getLastDiscoveredSeq(), highWater, 256);
        for (Map<String, Object> ball : batch) {
            long seq = ((Number) ball.get("seq")).longValue();
            jobs.save(new BallCommentary(matchId, seq));
            state.discovered(seq);
        }
        return batch.size();
    }

    /** Returns an old claim to the pending queue after a worker interruption. */
    @Transactional
    public int recover(String matchId, Instant cutoff) { return jobs.recover(matchId, cutoff); }

    /** Lists a bounded pending batch without exposing JPA entities. */
    @Transactional(readOnly = true)
    public List<Long> pending(String matchId, int limit) {
        return jobs.findByMatchIdAndStatusOrderBySeqAsc(matchId, "PENDING", PageRequest.of(0, limit))
                .stream().map(BallCommentary::getSeq).toList();
    }

    /** Atomically assigns one worker to a pending delivery. */
    @Transactional
    public boolean claim(String matchId, long seq) { return jobs.claim(matchId, seq, Instant.now()) == 1; }

    /** Stores a single completed line and publishes its event only after commit. */
    @Transactional
    public void complete(String matchId, long seq, AiServices.CommentaryResult result) {
        AiMatchState state = states.lock(matchId).orElseThrow();
        BallCommentary job = jobs.findById(new CommentaryId(matchId, seq)).orElseThrow();
        if (!"RUNNING".equals(job.getStatus())) return;
        job.complete(state.nextEventSequence(), result.text(), result.source(), Instant.now());
        long eventSeq = job.getEventSeq();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            /** Wakes readers only after the line and cursor commit. */
            @Override public void afterCommit() { events.publishEvent(new CommentaryCommitted(matchId, eventSeq)); }
        });
    }

    /** Returns a consistent committed completion cursor for REST and handshakes. */
    @Transactional(readOnly = true)
    public long highWater(String matchId) {
        matches.requireMatch(matchId);
        return states.findById(matchId).map(AiMatchState::getLastEventSeq).orElse(0L);
    }

    /** Reads a bounded completed page after an event cursor. */
    @Transactional(readOnly = true)
    public CommentaryResponse after(String matchId, long since, int limit) {
        if (since < 0 || limit < 1 || limit > 256) throw new IllegalArgumentException("Invalid commentary cursor or limit");
        long highWater = highWater(matchId);
        List<CommentaryView> items = jobs.findByMatchIdAndStatusAndEventSeqGreaterThanOrderByEventSeqAsc(
                matchId, "COMPLETE", since, PageRequest.of(0, limit)).stream().map(CommentaryView::from).toList();
        return new CommentaryResponse(items, highWater);
    }

    /** Reads the single completed result associated with one authoritative ball. */
    @Transactional(readOnly = true)
    public CommentaryView forBall(String matchId, long seq) {
        return jobs.findById(new CommentaryId(matchId, seq))
                .filter(job -> "COMPLETE".equals(job.getStatus()))
                .map(CommentaryView::from).orElse(null);
    }
}
