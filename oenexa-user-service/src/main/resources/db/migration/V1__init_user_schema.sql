-- OENEXA User Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS user_profiles (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_uuid       VARCHAR(64)  NOT NULL UNIQUE,
    email           VARCHAR(255) NOT NULL UNIQUE,
    display_name    VARCHAR(128),
    country_code    VARCHAR(8),
    account_tier    VARCHAR(32)  NOT NULL DEFAULT 'BASIC',
    kyc_status      VARCHAR(32)  NOT NULL DEFAULT 'NONE',
    status          VARCHAR(32)  NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_profiles_tier (account_tier)
);
