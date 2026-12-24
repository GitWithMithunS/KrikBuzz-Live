package com.krickbuzz.backend.ai.dto;

import com.krickbuzz.backend.ai.entity.BallCommentary;

/** Public commentary event keyed to a committed delivery. */
public record CommentaryView(String type, String matchId, long seq, long eventSeq,
                             String text, String source) {
    /** Maps one completed stored line to REST and WebSocket JSON. */
    public static CommentaryView from(BallCommentary row) {
        return new CommentaryView("commentary", row.getMatchId(), row.getSeq(),
                row.getEventSeq(), row.getText(), row.getSource());
    }
}
