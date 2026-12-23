package com.krickbuzz.backend.match.controller;

import java.util.Map;
import com.krickbuzz.backend.match.service.MatchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/matches")
public class MatchController {
    private final MatchService matches;

    public MatchController(MatchService matches) { this.matches = matches; }

    /** Returns the current live match card. */
    @GetMapping
    public Map<String, Object> list() { return matches.matches(); }

    /** Returns persisted deliveries after the caller's last sequence. */
    @GetMapping("/{id}/balls")
    public Map<String, Object> balls(@PathVariable String id, @RequestParam(defaultValue = "0") long since) {
        return matches.balls(id, since);
    }

    /** Lists completed and live cycles of a match. */
    @GetMapping("/{id}/cycles")
    public Map<String, Object> cycles(@PathVariable String id) { return matches.cycles(id); }

    /** Returns player and innings totals for a completed cycle. */
    @GetMapping("/{id}/cycles/{cycle}/summary")
    public Map<String, Object> summary(@PathVariable String id, @PathVariable int cycle) {
        return matches.summary(id, cycle);
    }
}
