-- ==============================================================================
-- OENEXA ENTERPRISE COMPLIANCE PLATFORM: CASE MANAGEMENT & REGULATORY INVESTIGATION DDL
-- Migration: V6__compliance_case_management_tables.sql
-- Security Level: Banking Grade | Version: 2.1
-- ==============================================================================

CREATE TABLE IF NOT EXISTS compliance_cases (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    case_id VARCHAR(64) NOT NULL UNIQUE,
    customer_id VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    assigned_officer VARCHAR(64),
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    reason VARCHAR(1024),
    decision VARCHAR(50),
    decision_notes VARCHAR(2048),
    sar_reference VARCHAR(128),
    regulatory_agency VARCHAR(50),
    filing_status VARCHAR(50),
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

CREATE INDEX IF NOT EXISTS idx_cc_case_id ON compliance_cases(case_id);
CREATE INDEX IF NOT EXISTS idx_cc_customer_id ON compliance_cases(customer_id);
CREATE INDEX IF NOT EXISTS idx_cc_status ON compliance_cases(status);
CREATE INDEX IF NOT EXISTS idx_cc_officer ON compliance_cases(assigned_officer);

CREATE TABLE IF NOT EXISTS case_evidence_attachments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    attachment_id VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_type VARCHAR(50) NOT NULL,
    file_hash_sha256 VARCHAR(64) NOT NULL,
    file_size_bytes BIGINT NOT NULL DEFAULT 0,
    storage_uri VARCHAR(512) NOT NULL,
    uploader_officer_id VARCHAR(64) NOT NULL,
    description VARCHAR(1024),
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

CREATE INDEX IF NOT EXISTS idx_ea_case_id ON case_evidence_attachments(case_id);
CREATE INDEX IF NOT EXISTS idx_ea_attachment_id ON case_evidence_attachments(attachment_id);
CREATE INDEX IF NOT EXISTS idx_ea_hash ON case_evidence_attachments(file_hash_sha256);

CREATE TABLE IF NOT EXISTS case_timeline_entries (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    timeline_id VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    actor VARCHAR(64) NOT NULL,
    old_value VARCHAR(256),
    new_value VARCHAR(256),
    notes VARCHAR(2048),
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

CREATE INDEX IF NOT EXISTS idx_tl_case_id ON case_timeline_entries(case_id);
CREATE INDEX IF NOT EXISTS idx_tl_timeline_id ON case_timeline_entries(timeline_id);
CREATE INDEX IF NOT EXISTS idx_tl_event_type ON case_timeline_entries(event_type);
