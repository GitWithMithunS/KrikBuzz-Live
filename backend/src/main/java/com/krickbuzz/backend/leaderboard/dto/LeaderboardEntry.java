package com.krickbuzz.backend.leaderboard.dto;

import java.util.UUID;

/** Public rank, score, and display name for one fan. */
public record LeaderboardEntry(UUID userId, String name, long points, int rank) {}
