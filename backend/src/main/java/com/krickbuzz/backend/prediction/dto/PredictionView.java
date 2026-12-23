package com.krickbuzz.backend.prediction.dto;

import java.util.UUID;
import com.krickbuzz.backend.prediction.entity.Prediction;

/** Public fields returned when a prediction is accepted. */
public record PredictionView(UUID id, int innings, int over, String bucket, String status) {
    /** Maps a stored prediction without exposing its entity. */
    public static PredictionView from(Prediction prediction) {
        return new PredictionView(prediction.getId(), prediction.getInningsNumber(),
                prediction.getOverNumber(), prediction.getBucket(), prediction.getStatus());
    }
}
