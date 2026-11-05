-- ==============================================================================
-- OENEXA ENTERPRISE COMPLIANCE PLATFORM: FRAUD ENGINE & RISK SCORING DDL
-- Migration: V5__compliance_fraud_engine_tables.sql
-- Security Level: Banking Grade | Version: 2.1
-- ==============================================================================

CREATE TABLE IF NOT EXISTS fraud_assessments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    assessment_id VARCHAR(64) NOT NULL UNIQUE,
    customer_id VARCHAR(64) NOT NULL,
    transaction_id VARCHAR(64),
    fraud_score INT NOT NULL DEFAULT 0,
    risk_tier VARCHAR(30) NOT NULL DEFAULT 'LOW',
    action VARCHAR(30) NOT NULL DEFAULT 'ALLOW',
    fraud_type VARCHAR(50),
    is_synthetic_identity BOOLEAN NOT NULL DEFAULT FALSE,
    is_deepfake BOOLEAN NOT NULL DEFAULT FALSE,
    is_bot BOOLEAN NOT NULL DEFAULT FALSE,
    is_account_takeover BOOLEAN NOT NULL DEFAULT FALSE,
    is_carding_velocity BOOLEAN NOT NULL DEFAULT FALSE,
    is_transaction_anomaly BOOLEAN NOT NULL DEFAULT FALSE,
    flagged_signals VARCHAR(2048),
    signal_breakdown VARCHAR(4096),
    recommended_action VARCHAR(50),
    audit_signature VARCHAR(256),
    uuid VARCHAR(64),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    version BIGINT NOT NULL DEFAULT 0,
    deleted_at TIMESTAMP NULL,
    deleted_by VARCHAR(64)
);

CREATE INDEX IF NOT EXISTS idx_fraud_assessments_customer ON fraud_assessments(customer_id);
CREATE INDEX IF NOT EXISTS idx_fraud_assessments_assessment ON fraud_assessments(assessment_id);
CREATE INDEX IF NOT EXISTS idx_fraud_assessments_tx ON fraud_assessments(transaction_id);
CREATE INDEX IF NOT EXISTS idx_fraud_assessments_score ON fraud_assessments(fraud_score);
CREATE INDEX IF NOT EXISTS idx_fraud_assessments_risk_tier ON fraud_assessments(risk_tier);
