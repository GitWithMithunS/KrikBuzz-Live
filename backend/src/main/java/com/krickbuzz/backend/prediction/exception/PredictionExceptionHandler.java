package com.krickbuzz.backend.prediction.exception;

import com.krickbuzz.backend.common.dto.ApiError;
import com.krickbuzz.backend.prediction.service.PredictionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Maps prediction conflicts to the shared API error shape. */
@RestControllerAdvice
public class PredictionExceptionHandler {
    /** Reports a second prediction for the same user and target. */
    @ExceptionHandler(PredictionService.DuplicatePrediction.class)
    ResponseEntity<ApiError> duplicate(PredictionService.DuplicatePrediction error) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of("PREDICTION_EXISTS", "Prediction already submitted for this over"));
    }

    /** Reports an over that has started, ended, or cannot occur. */
    @ExceptionHandler(PredictionService.PredictionLocked.class)
    ResponseEntity<ApiError> locked(PredictionService.PredictionLocked error) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(ApiError.of("PREDICTION_LOCKED", "Prediction window is closed"));
    }
}
