package com.krickbuzz.backend.prediction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import com.krickbuzz.backend.prediction.domain.PredictionScoring;
import org.junit.jupiter.api.Test;

class PredictionScoringTest {
    @Test
    void mapsRunBoundariesToApprovedBuckets() {
        assertEquals("0-5", PredictionScoring.bucketFor(0));
        assertEquals("0-5", PredictionScoring.bucketFor(5));
        assertEquals("6-10", PredictionScoring.bucketFor(6));
        assertEquals("6-10", PredictionScoring.bucketFor(10));
        assertEquals("11+", PredictionScoring.bucketFor(11));
        assertThrows(IllegalArgumentException.class, () -> PredictionScoring.bucketFor(-1));
    }

    @Test
    void awardsExactAdjacentAndDistantBuckets() {
        String[] buckets = {"0-5", "6-10", "11+"};
        for (int predicted = 0; predicted < buckets.length; predicted++) {
            for (int actual = 0; actual < buckets.length; actual++) {
                int distance = Math.abs(predicted - actual);
                assertEquals(distance == 0 ? 10 : distance == 1 ? 3 : 0,
                        PredictionScoring.points(buckets[predicted], buckets[actual]));
            }
        }
        assertThrows(IllegalArgumentException.class, () -> PredictionScoring.points("12+", "11+"));
    }
}
