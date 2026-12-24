package com.krickbuzz.backend.chat.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.AccessLevel;

/** Match-local chat sequence cursor. */
@Entity @Table(name = "chat_room_state")
@Getter @NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ChatRoomState {
    @Id @Column(name = "match_id", length = 40) private String matchId;
    @Column(name = "last_seq", nullable = false) private long lastSeq;

    /** Advances the room cursor while the row is locked. */
    public long nextSequence() { return ++lastSeq; }
}
