-- V4: Add user_id and currency columns with index to wallet_addresses
ALTER TABLE wallet_addresses ADD COLUMN user_id BIGINT;
ALTER TABLE wallet_addresses ADD COLUMN currency VARCHAR(20);
CREATE INDEX idx_wallet_addr_user_curr ON wallet_addresses (user_id, currency, blockchain);
