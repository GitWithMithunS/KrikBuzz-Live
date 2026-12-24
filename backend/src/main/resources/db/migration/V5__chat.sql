CREATE TABLE chat_room_state (
    match_id VARCHAR(40) NOT NULL PRIMARY KEY,
    last_seq BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_chat_room_match FOREIGN KEY (match_id) REFERENCES match_state(id)
);

CREATE TABLE chat_messages (
    id BINARY(16) NOT NULL PRIMARY KEY,
    match_id VARCHAR(40) NOT NULL,
    cycle INT NOT NULL,
    seq BIGINT NOT NULL,
    user_id BINARY(16) NOT NULL,
    text VARCHAR(500) NOT NULL,
    moderation_state VARCHAR(16) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_chat_match FOREIGN KEY (match_id) REFERENCES match_state(id),
    CONSTRAINT fk_chat_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT uq_chat_match_seq UNIQUE (match_id, seq),
    CONSTRAINT ck_chat_moderation CHECK (moderation_state = 'ACCEPTED'),
    INDEX ix_chat_user_time (user_id, created_at)
);
