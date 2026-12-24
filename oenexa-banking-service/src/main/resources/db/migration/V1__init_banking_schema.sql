-- OENEXA Banking Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS bank_accounts (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id        VARCHAR(128) NOT NULL,
    iban_masked    VARCHAR(64)  NOT NULL,
    currency       VARCHAR(16)  NOT NULL,
    status         VARCHAR(32)  NOT NULL DEFAULT 'PENDING_VERIFICATION',
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_bank_accounts_user (user_id)
);
