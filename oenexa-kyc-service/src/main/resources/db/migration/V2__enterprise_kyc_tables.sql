-- Migration V2: Enterprise Identity & KYC Tables
ALTER TABLE kyc_profiles
    ADD COLUMN kyc_level VARCHAR(50) DEFAULT 'LEVEL_1',
    ADD COLUMN due_diligence_type VARCHAR(50) DEFAULT 'CDD',
    ADD COLUMN risk_score INT DEFAULT 0,
    ADD COLUMN risk_band VARCHAR(50) DEFAULT 'LOW_RISK',
    ADD COLUMN trust_score INT DEFAULT 0,
    ADD COLUMN review_required BOOLEAN DEFAULT FALSE,
    ADD COLUMN approved_by VARCHAR(100),
    ADD COLUMN approved_at TIMESTAMP NULL,
    ADD COLUMN decision_notes TEXT,
    ADD COLUMN next_re_kyc_date TIMESTAMP NULL;

CREATE TABLE source_of_funds (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id CHAR(36) NOT NULL,
    source_type VARCHAR(50) NOT NULL,
    annual_income DECIMAL(18,2),
    currency VARCHAR(10) DEFAULT 'USD',
    employer_name VARCHAR(255),
    occupation VARCHAR(255),
    verified BOOLEAN DEFAULT FALSE,
    document_reference VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_sof_customer (customer_id)
) ENGINE=InnoDB;

CREATE TABLE source_of_wealth (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id CHAR(36) NOT NULL,
    wealth_type VARCHAR(50) NOT NULL,
    estimated_net_worth DECIMAL(18,2),
    currency VARCHAR(10) DEFAULT 'USD',
    wealth_description TEXT,
    verified BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_sow_customer (customer_id)
) ENGINE=InnoDB;

CREATE TABLE pep_screenings (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id CHAR(36) NOT NULL,
    is_pep BOOLEAN NOT NULL DEFAULT FALSE,
    pep_category VARCHAR(100),
    matched_name VARCHAR(255),
    country VARCHAR(100),
    position VARCHAR(255),
    confidence_score DOUBLE DEFAULT 0.0,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_pep_customer (customer_id)
) ENGINE=InnoDB;

CREATE TABLE sanctions_screenings (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id CHAR(36) NOT NULL,
    is_sanctioned BOOLEAN NOT NULL DEFAULT FALSE,
    list_name VARCHAR(100) NOT NULL,
    match_type VARCHAR(50) NOT NULL,
    matched_entity_name VARCHAR(255),
    match_score DOUBLE DEFAULT 0.0,
    sanction_program VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_sanctions_customer (customer_id)
) ENGINE=InnoDB;

CREATE TABLE kyc_risk_assessments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id CHAR(36) NOT NULL,
    jurisdiction_risk_score INT DEFAULT 0,
    product_risk_score INT DEFAULT 0,
    channel_risk_score INT DEFAULT 0,
    transaction_velocity_risk_score INT DEFAULT 0,
    anonymity_risk_score INT DEFAULT 0,
    pep_risk_score INT DEFAULT 0,
    sanctions_risk_score INT DEFAULT 0,
    total_risk_score INT NOT NULL,
    risk_band VARCHAR(50) NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_risk_customer (customer_id)
) ENGINE=InnoDB;

CREATE TABLE kyc_trust_assessments (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id CHAR(36) NOT NULL,
    identity_quality_score INT DEFAULT 0,
    historical_compliance_score INT DEFAULT 0,
    behavioral_stability_score INT DEFAULT 0,
    verification_breadth_score INT DEFAULT 0,
    biometric_confidence_score INT DEFAULT 0,
    total_trust_score INT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_trust_customer (customer_id)
) ENGINE=InnoDB;

CREATE TABLE kyc_decisions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    customer_id CHAR(36) NOT NULL,
    decision VARCHAR(50) NOT NULL,
    decision_reason_code VARCHAR(100) NOT NULL,
    risk_factor_breakdown TEXT,
    compliance_policy_version VARCHAR(100) NOT NULL,
    audit_identifier VARCHAR(100) NOT NULL,
    decision_timestamp TIMESTAMP NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    INDEX idx_decision_customer (customer_id)
) ENGINE=InnoDB;
