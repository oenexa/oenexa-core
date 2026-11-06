-- =============================================================================
-- OENEXA COMPLIANCE PLATFORM - PHASE 10g: TRUST ENGINE & COMPLIANCE GATEKEEPER
-- Flyway Migration V7: Trust Profiles and Gatekeeper Audit Evaluation Tables
-- =============================================================================

CREATE TABLE IF NOT EXISTS trust_profiles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    customer_id VARCHAR(64) NOT NULL UNIQUE,
    trust_score INT NOT NULL DEFAULT 500,
    trust_tier VARCHAR(32) NOT NULL DEFAULT 'MEDIUM_RISK',
    identity_score INT NOT NULL DEFAULT 500,
    device_score INT NOT NULL DEFAULT 500,
    fraud_score INT NOT NULL DEFAULT 100,
    risk_score INT NOT NULL DEFAULT 100,
    aml_score INT NOT NULL DEFAULT 50,
    behavioral_score INT NOT NULL DEFAULT 500,
    compliance_score INT NOT NULL DEFAULT 500,
    blockchain_risk_score INT NOT NULL DEFAULT 0,
    kyb_score INT NOT NULL DEFAULT 1000,
    account_vintage_days INT NOT NULL DEFAULT 30,
    audit_signature VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    INDEX idx_trust_profiles_score (trust_score),
    INDEX idx_trust_profiles_tier (trust_tier)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS gatekeeper_evaluations (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    evaluation_id VARCHAR(64) NOT NULL UNIQUE,
    customer_id VARCHAR(64) NOT NULL,
    correlation_id VARCHAR(64) NOT NULL,
    financial_action VARCHAR(64) NOT NULL,
    amount DECIMAL(19, 4),
    currency VARCHAR(16),
    wallet_address VARCHAR(128),
    network VARCHAR(32),
    device_id VARCHAR(64),
    approved BOOLEAN NOT NULL DEFAULT FALSE,
    decision VARCHAR(32) NOT NULL,
    trust_score INT NOT NULL,
    trust_tier VARCHAR(32) NOT NULL,
    kyc_level VARCHAR(32) NOT NULL,
    sanctions_screening_passed BOOLEAN NOT NULL,
    pep_screening_passed BOOLEAN NOT NULL,
    fraud_score INT NOT NULL,
    aml_risk_score INT NOT NULL,
    blockchain_risk VARCHAR(32) NOT NULL,
    violations TEXT,
    audit_signature VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    INDEX idx_gatekeeper_customer (customer_id),
    INDEX idx_gatekeeper_eval_id (evaluation_id),
    INDEX idx_gatekeeper_decision (decision),
    INDEX idx_gatekeeper_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
