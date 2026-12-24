-- OENEXA Security Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS secret_keys (
    id                BIGINT AUTO_INCREMENT PRIMARY KEY,
    key_name          VARCHAR(128) NOT NULL,
    key_version       INT          NOT NULL,
    algorithm         VARCHAR(64)  NOT NULL,
    secret_ciphertext TEXT         NOT NULL,
    status            VARCHAR(32)  NOT NULL,
    expires_at        TIMESTAMP    NULL,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_secret_key_version (key_name, key_version)
);
