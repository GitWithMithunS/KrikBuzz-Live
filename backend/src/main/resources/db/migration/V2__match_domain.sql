CREATE TABLE match_state (
    id VARCHAR(40) NOT NULL PRIMARY KEY,
    last_seq BIGINT NOT NULL DEFAULT 0,
    current_cycle INT NOT NULL DEFAULT 0
);

CREATE TABLE match_cycles (
    match_id VARCHAR(40) NOT NULL,
    cycle INT NOT NULL,
    format VARCHAR(8) NOT NULL,
    team_a VARCHAR(80) NOT NULL,
    team_b VARCHAR(80) NOT NULL,
    status VARCHAR(16) NOT NULL,
    result_text VARCHAR(200) NULL,
    started_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    completed_at TIMESTAMP(6) NULL,
    PRIMARY KEY (match_id, cycle),
    CONSTRAINT fk_cycles_match FOREIGN KEY (match_id) REFERENCES match_state(id),
    CONSTRAINT ck_cycle_format CHECK (format IN ('T20', 'ODI'))
);

CREATE TABLE innings (
    match_id VARCHAR(40) NOT NULL,
    cycle INT NOT NULL,
    number INT NOT NULL,
    batting_team VARCHAR(80) NOT NULL,
    bowling_team VARCHAR(80) NOT NULL,
    runs INT NOT NULL DEFAULT 0,
    wickets INT NOT NULL DEFAULT 0,
    legal_balls INT NOT NULL DEFAULT 0,
    striker_number INT NOT NULL DEFAULT 1,
    non_striker_number INT NOT NULL DEFAULT 2,
    next_batter_number INT NOT NULL DEFAULT 3,
    status VARCHAR(16) NOT NULL,
    PRIMARY KEY (match_id, cycle, number),
    CONSTRAINT fk_innings_cycle FOREIGN KEY (match_id, cycle) REFERENCES match_cycles(match_id, cycle)
);

CREATE TABLE players (
    id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    match_id VARCHAR(40) NOT NULL,
    cycle INT NOT NULL,
    team VARCHAR(80) NOT NULL,
    display_name VARCHAR(80) NOT NULL,
    batting_position INT NOT NULL,
    CONSTRAINT uq_player_position UNIQUE (match_id, cycle, team, batting_position),
    CONSTRAINT uq_player_name UNIQUE (match_id, cycle, team, display_name),
    CONSTRAINT fk_players_cycle FOREIGN KEY (match_id, cycle) REFERENCES match_cycles(match_id, cycle)
);

CREATE TABLE player_match_summaries (
    match_id VARCHAR(40) NOT NULL,
    cycle INT NOT NULL,
    player_id BIGINT NOT NULL,
    batting_runs INT NOT NULL DEFAULT 0,
    balls_faced INT NOT NULL DEFAULT 0,
    fours INT NOT NULL DEFAULT 0,
    sixes INT NOT NULL DEFAULT 0,
    dismissed BOOLEAN NOT NULL DEFAULT FALSE,
    bowling_legal_balls INT NOT NULL DEFAULT 0,
    runs_conceded INT NOT NULL DEFAULT 0,
    wickets INT NOT NULL DEFAULT 0,
    wides INT NOT NULL DEFAULT 0,
    no_balls INT NOT NULL DEFAULT 0,
    catches INT NOT NULL DEFAULT 0,
    run_outs INT NOT NULL DEFAULT 0,
    PRIMARY KEY (match_id, cycle, player_id),
    CONSTRAINT fk_summary_player FOREIGN KEY (player_id) REFERENCES players(id),
    CONSTRAINT fk_summary_cycle FOREIGN KEY (match_id, cycle) REFERENCES match_cycles(match_id, cycle)
);

CREATE TABLE deliveries (
    match_id VARCHAR(40) NOT NULL,
    seq BIGINT NOT NULL,
    cycle INT NOT NULL,
    innings_number INT NOT NULL,
    over_number INT NOT NULL,
    ball_number INT NOT NULL,
    striker_id BIGINT NOT NULL,
    non_striker_id BIGINT NOT NULL,
    bowler_id BIGINT NOT NULL,
    batter_runs INT NOT NULL,
    wide INT NOT NULL,
    no_ball INT NOT NULL,
    bye INT NOT NULL,
    leg_bye INT NOT NULL,
    penalty INT NOT NULL,
    total_runs INT NOT NULL,
    legal_delivery BOOLEAN NOT NULL,
    wicket BOOLEAN NOT NULL,
    wicket_kind VARCHAR(20) NULL,
    score_runs INT NOT NULL,
    score_wickets INT NOT NULL,
    score_legal_balls INT NOT NULL,
    occurred_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (match_id, seq),
    INDEX ix_deliveries_cycle (match_id, cycle, innings_number, seq),
    CONSTRAINT fk_delivery_cycle FOREIGN KEY (match_id, cycle) REFERENCES match_cycles(match_id, cycle),
    CONSTRAINT fk_delivery_striker FOREIGN KEY (striker_id) REFERENCES players(id),
    CONSTRAINT fk_delivery_bowler FOREIGN KEY (bowler_id) REFERENCES players(id)
);
