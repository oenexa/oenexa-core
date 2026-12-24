-- OENEXA Admin Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS launch_rollout_config (
    id                          BIGINT AUTO_INCREMENT PRIMARY KEY,
    stage                       VARCHAR(32) NOT NULL DEFAULT 'PRIVATE_BETA',
    public_beta_rollout_percent INT         NOT NULL DEFAULT 25,
    third_party_audit_signed    BOOLEAN     NOT NULL DEFAULT FALSE,
    updated_at                  TIMESTAMP   NOT NULL DEFAULT CURRENT_TIMESTAMP
);
