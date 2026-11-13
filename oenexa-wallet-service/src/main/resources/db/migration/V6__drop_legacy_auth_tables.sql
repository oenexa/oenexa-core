-- ═════════════════════════════════════════════════════════════════════════════
-- OENEXA Wallet Service — Drop Redundant Legacy Auth Tables (DAT-03)
-- ═════════════════════════════════════════════════════════════════════════════
-- All user credentials, roles, sessions, and MFA are authoritatively managed
-- in identity_db by oenexa-identity-service (id.oenexa.com).
-- Wallet service operates purely on gateway-propagated X-Oenexa-Sub (owner_sub).

DROP TABLE IF EXISTS user_roles;
DROP TABLE IF EXISTS users;
DROP TABLE IF EXISTS roles;
