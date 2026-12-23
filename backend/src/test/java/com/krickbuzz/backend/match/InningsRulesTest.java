package com.krickbuzz.backend.match;

import com.krickbuzz.backend.match.domain.InningsRules;
import com.krickbuzz.backend.match.domain.Scoring;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class InningsRulesTest {
    @Test
    void alternatesFormatsAndEnforcesLimits() {
        assertEquals("T20", InningsRules.format(1));
        assertEquals("ODI", InningsRules.format(2));
        assertEquals(120, InningsRules.maxLegalBalls("T20"));
        assertEquals(300, InningsRules.maxLegalBalls("ODI"));
        assertFalse(InningsRules.ended("T20", 1, new Scoring.Score(100, 0, 119), 0));
        assertTrue(InningsRules.ended("T20", 1, new Scoring.Score(100, 0, 120), 0));
        assertFalse(InningsRules.ended("ODI", 1, new Scoring.Score(100, 0, 120), 0));
        assertTrue(InningsRules.ended("ODI", 1, new Scoring.Score(100, 0, 300), 0));
    }

    @Test
    void endsOnAllOutOrSuccessfulChaseAndReportsTie() {
        assertTrue(InningsRules.ended("ODI", 1, new Scoring.Score(90, 10, 70), 0));
        assertFalse(InningsRules.ended("T20", 2, new Scoring.Score(100, 2, 50), 100));
        assertTrue(InningsRules.ended("T20", 2, new Scoring.Score(101, 2, 50), 100));
        assertEquals("Tie", InningsRules.result(100, 100, "A", "B"));
        assertEquals("A won", InningsRules.result(100, 99, "A", "B"));
        assertEquals("B won", InningsRules.result(100, 101, "A", "B"));
    }
}
