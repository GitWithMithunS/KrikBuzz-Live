package com.krickbuzz.backend.match;

import com.krickbuzz.backend.match.domain.Scoring;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class ScoringTest {
    @Test
    void legalBallsAndExtrasStaySeparate() {
        Scoring.Score score = new Scoring.Score(0, 0, 5);
        score = score.apply(new Scoring.Delivery(0, 1, 0, 0, 0, 0, null));
        assertEquals(1, score.runs());
        assertEquals(5, score.legalBalls());
        score = score.apply(new Scoring.Delivery(4, 0, 1, 0, 0, 0, null));
        assertEquals(6, score.runs());
        assertEquals(5, score.legalBalls());
        score = score.apply(new Scoring.Delivery(0, 0, 0, 2, 0, 0, null));
        assertEquals(8, score.runs());
        assertEquals(6, score.legalBalls());
        assertEquals("1.0", score.overs());
    }

    @Test
    void wicketsAndBowlerCreditAreDistinct() {
        Scoring.Score score = new Scoring.Score(10, 0, 0)
                .apply(new Scoring.Delivery(0, 0, 0, 0, 0, 0, "RUN_OUT"));
        assertEquals(1, score.wickets());
        assertFalse(new Scoring.Delivery(0, 0, 0, 0, 0, 0, "RUN_OUT").bowlerWicket());
        assertTrue(new Scoring.Delivery(0, 0, 0, 0, 0, 0, "CAUGHT").bowlerWicket());
    }

    @Test
    void byesDoNotCountAgainstBowlerAndNoBallIsIllegal() {
        Scoring.Delivery bye = new Scoring.Delivery(0, 0, 0, 0, 1, 0, null);
        assertEquals(1, bye.total());
        assertEquals(0, bye.bowlerConceded());
        assertTrue(bye.legal());
        Scoring.Delivery noBall = new Scoring.Delivery(1, 0, 1, 0, 0, 0, null);
        assertFalse(noBall.legal());
        assertEquals(2, noBall.total());
        assertEquals(2, noBall.bowlerConceded());
    }

    @Test
    void overAndBallNumbersUseLegalDeliveries() {
        Scoring.Score score = new Scoring.Score(0, 0, 11);
        assertEquals(1, score.over());
        assertEquals(6, score.nextBall());
        score = score.apply(new Scoring.Delivery(6, 0, 0, 0, 0, 0, null));
        assertEquals(2, score.over());
        assertEquals(1, score.nextBall());
        assertEquals("2.0", score.overs());
    }

    @Test
    void rejectsImpossibleExtraAndWicketCombinations() {
        assertThrows(IllegalArgumentException.class,
                () -> new Scoring.Delivery(0, 1, 1, 0, 0, 0, null));
        assertThrows(IllegalArgumentException.class,
                () -> new Scoring.Delivery(4, 1, 0, 0, 0, 0, null));
        assertThrows(IllegalArgumentException.class,
                () -> new Scoring.Delivery(0, 0, 1, 0, 0, 0, "BOWLED"));
        assertThrows(IllegalArgumentException.class,
                () -> new Scoring.Delivery(0, 1, 0, 0, 0, 0, "CAUGHT"));
        assertTrue(new Scoring.Delivery(0, 1, 0, 0, 0, 0, "STUMPED").wicket());
        assertTrue(new Scoring.Delivery(0, 0, 1, 0, 0, 0, "RUN_OUT").wicket());
    }
}
