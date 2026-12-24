-- OENEXA Analytics Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS platform_metric_rollups (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    metric_name  VARCHAR(128)    NOT NULL,
    region       VARCHAR(32)     NOT NULL DEFAULT 'global',
    metric_value DECIMAL(36, 8)  NOT NULL,
    bucket_at    TIMESTAMP       NOT NULL,
    INDEX idx_analytics_metric_bucket (metric_name, bucket_at)
);
