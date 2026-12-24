-- OENEXA Notification Service — Flyway Baseline Migration V1
CREATE TABLE IF NOT EXISTS notification_deliveries (
    id           BIGINT AUTO_INCREMENT PRIMARY KEY,
    recipient    VARCHAR(255) NOT NULL,
    channel      VARCHAR(32)  NOT NULL,
    template     VARCHAR(128) NOT NULL,
    status       VARCHAR(32)  NOT NULL DEFAULT 'QUEUED',
    attempts     INT          NOT NULL DEFAULT 0,
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_notif_recipient (recipient)
);
