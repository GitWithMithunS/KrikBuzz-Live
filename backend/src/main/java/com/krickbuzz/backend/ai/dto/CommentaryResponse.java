package com.krickbuzz.backend.ai.dto;

import java.util.List;

/** Bounded commentary catch-up page and its completion cursor. */
public record CommentaryResponse(List<CommentaryView> commentary, long lastEventSeq) {}
