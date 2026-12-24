-- OENEXA Reporting Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS generated_reports (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    report_uuid     VARCHAR(64)  NOT NULL UNIQUE,
    report_type     VARCHAR(64)  NOT NULL,
    format          VARCHAR(16)  NOT NULL,
    requested_by    VARCHAR(128) NOT NULL,
    sha3_checksum   VARCHAR(64),
    status          VARCHAR(32)  NOT NULL DEFAULT 'COMPLETED',
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_reports_user (requested_by),
    INDEX idx_reports_type (report_type)
);
