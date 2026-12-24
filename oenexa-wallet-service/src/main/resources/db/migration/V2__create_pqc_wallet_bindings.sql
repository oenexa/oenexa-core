CREATE TABLE IF NOT EXISTS pqc_wallet_bindings (
    id                      BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id                 VARCHAR(128) NOT NULL,
    canonical_address       VARCHAR(66)  NOT NULL UNIQUE,
    public_key_hex          TEXT         NOT NULL,
    public_key_fingerprint  VARCHAR(64)  NOT NULL,
    algorithm               VARCHAR(32)  NOT NULL DEFAULT 'ML-DSA-65',
    binding_version         VARCHAR(16)  NOT NULL DEFAULT 'v1',
    challenge_id            VARCHAR(64)  NOT NULL UNIQUE,
    status                  VARCHAR(24)  NOT NULL DEFAULT 'VERIFIED',
    verified_at             TIMESTAMP    NOT NULL,
    created_at              TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_pqc_bindings_user (user_id),
    INDEX idx_pqc_bindings_status (status)
);
