package com.krickbuzz.backend.prediction.controller;

import java.util.UUID;
import com.krickbuzz.backend.prediction.dto.PredictionRequest;
import com.krickbuzz.backend.prediction.dto.PredictionResponse;
import com.krickbuzz.backend.prediction.service.PredictionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated HTTP entry point for over predictions. */
@RestController
@RequestMapping("/api/matches/{id}/predictions")
public class PredictionController {
    private final PredictionService predictions;

    public PredictionController(PredictionService predictions) { this.predictions = predictions; }

    /** Creates one prediction for the current cycle's future over. */
    @PostMapping
    public ResponseEntity<PredictionResponse> submit(@PathVariable String id,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PredictionRequest request) {
        PredictionResponse response = predictions.submit(id, UUID.fromString(jwt.getSubject()), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
