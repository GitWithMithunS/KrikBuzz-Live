package com.krickbuzz.backend.leaderboard.controller;

import com.krickbuzz.backend.leaderboard.dto.LeaderboardResponse;
import com.krickbuzz.backend.leaderboard.service.LeaderboardService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public HTTP entry point for persisted fan rankings. */
@RestController
@RequestMapping("/api/matches/{id}/leaderboard")
public class LeaderboardController {
    private final LeaderboardService leaderboards;

    public LeaderboardController(LeaderboardService leaderboards) { this.leaderboards = leaderboards; }

    /** Returns a match's ranked fans from awarded prediction points. */
    @GetMapping
    public LeaderboardResponse get(@PathVariable String id) { return leaderboards.leaderboard(id); }
}
