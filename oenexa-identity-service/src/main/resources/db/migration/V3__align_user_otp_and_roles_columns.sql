-- Aligns `users` with UserEntity fields and creates `identity_graph_edges`
-- (replaces duplicate V1__init_users.sql collision cleanly).

ALTER TABLE users
    MODIFY COLUMN first_name VARCHAR(100) NULL,
    MODIFY COLUMN last_name VARCHAR(100) NULL,
    MODIFY COLUMN phone_number VARCHAR(20) NULL,
    ADD COLUMN roles VARCHAR(255) NOT NULL DEFAULT 'USER',
    ADD COLUMN email_otp VARCHAR(32) NULL,
    ADD COLUMN email_otp_expires_at DATETIME NULL,
    ADD COLUMN phone_otp VARCHAR(32) NULL,
    ADD COLUMN phone_otp_expires_at DATETIME NULL;

ALTER TABLE user_sessions
    MODIFY COLUMN session_token VARCHAR(750) NOT NULL;

CREATE TABLE IF NOT EXISTS identity_graph_edges (
    id                 BIGINT PRIMARY KEY AUTO_INCREMENT,
    edge_id            VARCHAR(64) NOT NULL UNIQUE,
    source_customer_id VARCHAR(64) NOT NULL,
    target_customer_id VARCHAR(64) NOT NULL,
    relation_type      VARCHAR(64) NOT NULL,
    confidence_score   INT NOT NULL DEFAULT 100,
    created_at         TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at         TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    created_by         VARCHAR(100) NULL,
    updated_by         VARCHAR(100) NULL,
    INDEX idx_edge_id (edge_id),
    INDEX idx_edge_source (source_customer_id),
    INDEX idx_edge_target (target_customer_id)
) ENGINE=InnoDB;
