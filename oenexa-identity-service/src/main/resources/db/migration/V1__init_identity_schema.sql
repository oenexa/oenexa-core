-- OENEXA Identity Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS users (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    uuid                VARCHAR(64)  NOT NULL UNIQUE,
    email               VARCHAR(255) NOT NULL UNIQUE,
    phone_number        VARCHAR(64)  UNIQUE,
    password_hash       VARCHAR(255) NOT NULL,
    roles               VARCHAR(255) NOT NULL DEFAULT 'ROLE_USER',
    account_status      VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    kyc_status          VARCHAR(32)  NOT NULL DEFAULT 'NONE',
    mfa_enabled         BOOLEAN      NOT NULL DEFAULT FALSE,
    failed_login_count  INT          NOT NULL DEFAULT 0,
    locked_until        TIMESTAMP    NULL,
    created_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS user_sessions (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id             BIGINT       NOT NULL,
    refresh_token_hash  VARCHAR(128) NOT NULL,
    device_fingerprint  VARCHAR(255),
    ip_address          VARCHAR(64),
    revoked             BOOLEAN      NOT NULL DEFAULT FALSE,
    expires_at          TIMESTAMP    NOT NULL,
    created_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_sessions_user (user_id)
);

CREATE TABLE IF NOT EXISTS login_audits (
    id                  BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id             BIGINT       NOT NULL,
    outcome             VARCHAR(32)  NOT NULL,
    ip_address          VARCHAR(64),
    device_fingerprint  VARCHAR(255),
    reason              VARCHAR(255),
    created_at          TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_login_audits_user (user_id)
);
