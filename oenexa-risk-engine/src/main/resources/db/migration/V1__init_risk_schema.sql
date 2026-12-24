-- OENEXA Risk Engine — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS risk_assessments (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id       VARCHAR(128)   NOT NULL,
    exposure_usd  DECIMAL(36, 4) NOT NULL,
    margin_ratio  DECIMAL(10, 6) NOT NULL,
    risk_tier     VARCHAR(32)    NOT NULL,
    evaluated_at  TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_risk_user (user_id)
);
