package com.krickbuzz.backend.leaderboard.dto;

import java.util.List;

/** Ordered leaderboard entries for the stable match identity. */
public record LeaderboardResponse(List<LeaderboardEntry> entries) {}
