CREATE TABLE push_subscriptions (
    endpoint_hash CHAR(64) NOT NULL PRIMARY KEY,
    user_id BINARY(16) NOT NULL,
    endpoint VARCHAR(2048) NOT NULL,
    p256dh VARCHAR(256) NOT NULL,
    auth_secret VARCHAR(128) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    CONSTRAINT fk_push_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX ix_push_subscriptions_user ON push_subscriptions(user_id);

CREATE TABLE push_delivery_cursors (
    match_id VARCHAR(32) NOT NULL PRIMARY KEY,
    last_seq BIGINT NOT NULL
);
