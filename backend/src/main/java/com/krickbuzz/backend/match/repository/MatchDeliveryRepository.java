package com.krickbuzz.backend.match.repository;

import java.util.List;
import com.krickbuzz.backend.match.entity.DeliveryId;
import com.krickbuzz.backend.match.entity.MatchDelivery;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

/** Reads persisted deliveries in match-wide sequence order. */
public interface MatchDeliveryRepository extends JpaRepository<MatchDelivery, DeliveryId> {
    /** Returns all balls after a sequence for REST catch-up. */
    List<MatchDelivery> findAllByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, long since);
    /** Returns a bounded ascending range for WebSocket replay. */
    List<MatchDelivery> findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc(
            String matchId, long since, long through, Pageable page);

    /** Checks whether the first delivery of a target over has been persisted. */
    boolean existsByMatchIdAndCycleAndInningsNumberAndOverNumber(
            String matchId, int cycle, int inningsNumber, int overNumber);

    /** Reads every delivery in an over to derive authoritative runs. */
    List<MatchDelivery> findAllByMatchIdAndCycleAndInningsNumberAndOverNumberOrderBySeqAsc(
            String matchId, int cycle, int inningsNumber, int overNumber);

    /** Reads the latest bounded deliveries for a live analysis snapshot. */
    List<MatchDelivery> findByMatchIdAndCycleOrderBySeqDesc(String matchId, int cycle, Pageable page);

    /** Reads wicket deliveries to describe how each batter was dismissed. */
    List<MatchDelivery> findByMatchIdAndCycleAndWicketTrueOrderBySeqAsc(String matchId, int cycle);
}
