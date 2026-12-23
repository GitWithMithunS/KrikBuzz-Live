package com.krickbuzz.backend.common.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {
    /** Reports the exact public health payload. */
    @GetMapping("/api/health")
    public Map<String, String> health() { return Map.of("status", "ok"); }
}
