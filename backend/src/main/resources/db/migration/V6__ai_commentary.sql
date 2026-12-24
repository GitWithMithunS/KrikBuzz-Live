CREATE TABLE ai_match_state (
    match_id VARCHAR(40) NOT NULL PRIMARY KEY,
    last_discovered_seq BIGINT NOT NULL DEFAULT 0,
    last_event_seq BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_ai_state_match FOREIGN KEY (match_id) REFERENCES match_state(id)
);

CREATE TABLE ball_commentary (
    match_id VARCHAR(40) NOT NULL,
    seq BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    source VARCHAR(16) NULL,
    text VARCHAR(500) NULL,
    event_seq BIGINT NULL,
    claimed_at TIMESTAMP(6) NULL,
    completed_at TIMESTAMP(6) NULL,
    PRIMARY KEY (match_id, seq),
    CONSTRAINT fk_commentary_ball FOREIGN KEY (match_id, seq) REFERENCES deliveries(match_id, seq),
    CONSTRAINT ck_commentary_status CHECK (status IN ('PENDING','RUNNING','COMPLETE')),
    CONSTRAINT ck_commentary_source CHECK (source IS NULL OR source IN ('AI','TEMPLATE')),
    CONSTRAINT uq_commentary_event UNIQUE (match_id, event_seq),
    INDEX ix_commentary_pending (status, seq)
);
