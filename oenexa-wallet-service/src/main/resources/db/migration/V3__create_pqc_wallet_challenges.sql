-- UTC epoch milliseconds preserve the exact signed expiry across JDBC drivers and time zones.
CREATE TABLE pqc_wallet_challenges (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    challenge_id      VARCHAR(64)  NOT NULL UNIQUE,
    user_id           VARCHAR(128) NOT NULL,
    public_key_hex    TEXT         NOT NULL,
    canonical_address VARCHAR(66)  NOT NULL,
    algorithm         VARCHAR(32)  NOT NULL,
    binding_version   VARCHAR(16)  NOT NULL,
    nonce_hex         VARCHAR(64)  NOT NULL,
    issued_at_ms      BIGINT       NOT NULL,
    expires_at_ms     BIGINT       NOT NULL,
    consumed_at_ms    BIGINT,
    CONSTRAINT ck_pqc_challenge_lifetime CHECK (issued_at_ms < expires_at_ms),
    CONSTRAINT ck_pqc_challenge_consumption CHECK (
        consumed_at_ms IS NULL OR (consumed_at_ms >= issued_at_ms AND consumed_at_ms < expires_at_ms)
    ),
    INDEX idx_pqc_challenges_expiry (expires_at_ms)
);
