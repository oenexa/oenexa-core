CREATE TABLE IF NOT EXISTS blockchain_screenings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    screening_id VARCHAR(64) NOT NULL UNIQUE,
    wallet_address VARCHAR(128) NOT NULL,
    network VARCHAR(30) NOT NULL,
    risk_score INT NOT NULL DEFAULT 0,
    risk_category VARCHAR(30) NOT NULL DEFAULT 'LOW',
    action VARCHAR(30) NOT NULL DEFAULT 'ALLOW',
    cluster_type VARCHAR(50) NOT NULL DEFAULT 'CLEAN_RETAIL',
    direct_exposure_pct DOUBLE NOT NULL DEFAULT 0.0,
    indirect_exposure_pct DOUBLE NOT NULL DEFAULT 0.0,
    hops_count INT NOT NULL DEFAULT 1,
    has_mixer_exposure BOOLEAN NOT NULL DEFAULT FALSE,
    has_darknet_exposure BOOLEAN NOT NULL DEFAULT FALSE,
    has_sanction_exposure BOOLEAN NOT NULL DEFAULT FALSE,
    has_ransomware_exposure BOOLEAN NOT NULL DEFAULT FALSE,
    blocked BOOLEAN NOT NULL DEFAULT FALSE,
    cluster_label VARCHAR(100),
    exposure_breakdown VARCHAR(1000),
    audit_signature VARCHAR(256),
    customer_id VARCHAR(64),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_bcs_wallet ON blockchain_screenings(wallet_address);
CREATE INDEX IF NOT EXISTS idx_bcs_network ON blockchain_screenings(network);
CREATE INDEX IF NOT EXISTS idx_bcs_risk_category ON blockchain_screenings(risk_category);
CREATE INDEX IF NOT EXISTS idx_bcs_customer ON blockchain_screenings(customer_id);

CREATE TABLE IF NOT EXISTS counterparty_vasps (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    vasp_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    legal_name VARCHAR(200) NOT NULL,
    lei VARCHAR(50),
    jurisdiction_country VARCHAR(10) NOT NULL,
    licensing_status VARCHAR(30) NOT NULL DEFAULT 'LICENSED',
    compliance_score INT NOT NULL DEFAULT 80,
    travel_rule_protocol VARCHAR(30) NOT NULL DEFAULT 'TRISA',
    is_sanctioned BOOLEAN NOT NULL DEFAULT FALSE,
    api_endpoint VARCHAR(256),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_vasp_id ON counterparty_vasps(vasp_id);
CREATE INDEX IF NOT EXISTS idx_vasp_jurisdiction ON counterparty_vasps(jurisdiction_country);
CREATE INDEX IF NOT EXISTS idx_vasp_licensing ON counterparty_vasps(licensing_status);

CREATE TABLE IF NOT EXISTS travel_rule_transfers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    transfer_id VARCHAR(64) NOT NULL UNIQUE,
    transaction_hash VARCHAR(128),
    network VARCHAR(30) NOT NULL,
    asset_symbol VARCHAR(20) NOT NULL,
    amount DOUBLE NOT NULL,
    usd_value DOUBLE NOT NULL,
    originator_customer_id VARCHAR(64) NOT NULL,
    originator_legal_name VARCHAR(200) NOT NULL,
    originator_account_or_wallet VARCHAR(128) NOT NULL,
    originator_address VARCHAR(256),
    originator_country VARCHAR(10),
    originator_national_id VARCHAR(64),
    originator_id_type VARCHAR(30),
    originator_vasp_id VARCHAR(64) NOT NULL,
    beneficiary_legal_name VARCHAR(200) NOT NULL,
    beneficiary_account_or_wallet VARCHAR(128) NOT NULL,
    beneficiary_country VARCHAR(10),
    beneficiary_vasp_id VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'INITIATED',
    rejection_reason VARCHAR(500),
    ivms101_payload TEXT,
    audit_signature VARCHAR(256),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by VARCHAR(64),
    updated_by VARCHAR(64),
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_trt_transfer_id ON travel_rule_transfers(transfer_id);
CREATE INDEX IF NOT EXISTS idx_trt_tx_hash ON travel_rule_transfers(transaction_hash);
CREATE INDEX IF NOT EXISTS idx_trt_originator_cust ON travel_rule_transfers(originator_customer_id);
CREATE INDEX IF NOT EXISTS idx_trt_status ON travel_rule_transfers(status);
