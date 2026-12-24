-- OENEXA KYC Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS kyc_verifications (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id  VARCHAR(64)  NOT NULL,
    tier         VARCHAR(32)  NOT NULL DEFAULT 'TIER1',
    status       VARCHAR(32)  NOT NULL DEFAULT 'PENDING',
    document_url VARCHAR(512),
    reviewed_at  TIMESTAMP    NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_kyc_customer (customer_id)
);
