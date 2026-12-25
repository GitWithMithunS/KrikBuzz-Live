package com.krickbuzz.backend.match.controller;

import java.util.Map;
import com.krickbuzz.backend.match.service.MatchService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;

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

    /** Returns stored player and innings totals while a cycle is live or complete. */
    @GetMapping("/{id}/cycles/{cycle}/scorecard")
    public Map<String, Object> scorecard(@PathVariable String id, @PathVariable int cycle) {
        return matches.scorecard(id, cycle);
    }

    /** Lets an ADMIN advance the demo by one committed delivery. */
    @PostMapping("/{id}/simulate")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Boolean> simulate(@PathVariable String id) {
        if (!"demo".equals(id)) throw new MatchService.MatchNotFound();
        matches.tick();
        return Map.of("accepted", true);
    }
}
