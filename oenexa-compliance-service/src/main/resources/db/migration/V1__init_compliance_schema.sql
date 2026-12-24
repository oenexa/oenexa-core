-- OENEXA Compliance Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS compliance_decisions (
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    decision_uuid  VARCHAR(64)  NOT NULL UNIQUE,
    subject_id     VARCHAR(128) NOT NULL,
    decision_type  VARCHAR(64)  NOT NULL,
    outcome        VARCHAR(32)  NOT NULL,
    risk_score     DECIMAL(8,2) NOT NULL DEFAULT 0,
    signature_hex  VARCHAR(128),
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_compliance_subject (subject_id)
);
