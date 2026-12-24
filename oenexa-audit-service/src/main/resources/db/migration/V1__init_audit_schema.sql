-- OENEXA Audit Service — Flyway Baseline Migration V1 (Immutable Hash-Chained Audit Trail)
CREATE TABLE IF NOT EXISTS audit_logs (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    event_uuid      VARCHAR(64)  NOT NULL UNIQUE,
    service_name    VARCHAR(64)  NOT NULL,
    actor_id        VARCHAR(128) NOT NULL,
    action          VARCHAR(128) NOT NULL,
    resource_type   VARCHAR(64)  NOT NULL,
    resource_id     VARCHAR(128),
    outcome         VARCHAR(32)  NOT NULL,
    previous_hash   VARCHAR(64),
    entry_hash      VARCHAR(64),
    metadata_json   TEXT,
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_audit_actor (actor_id),
    INDEX idx_audit_action (action),
    INDEX idx_audit_created (created_at)
);
