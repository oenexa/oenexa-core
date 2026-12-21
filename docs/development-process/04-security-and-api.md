# OENEXA Core — Security Architecture & API Standards

> Part of the [OENEXA Core Development Process Guides](./README.md). See [01 — Modules & Ports](./01-architecture-and-modules.md) for service ports.

## 1. Security Stack

- **Flow:** `Client -> API Gateway (:8080, Redis Rate Limit, CORS, JWT Check) -> Identity (:8081) / Target Service`
- **Defense Controls:** TLS 1.3 transport; Spring Cloud Gateway WAF/throttling; RS256 JWT (`15m` TTL carrying `sub`, `roles`, `userId`, `email`, `kycTier`, `accountTier`); RBAC + ABAC (8 roles); AES-256-GCM at rest; Argon2id passwords; TOTP MFA (RFC 6238); ML fraud scoring.

## 2. REST API Conventions & Envelope

- **Standards:** URL-versioned `/api/v1/{resource}` (`kebab-case` nouns), cursor pagination, query filtering (`?status=ACTIVE&from=...`), RFC 7807 error details, and uniform `ApiResponse<T>` envelope (`{ success, message, data, timestamp }`).

| Service | Prefix | Primary Endpoints |
| :--- | :--- | :--- |
| Identity | `/api/v1/auth` | `register`, `login`, `verify-email`, `verify-phone`, `enable-mfa`, `refresh`, `logout` |
| User | `/api/v1/users` | `/me`, `/me/settings`, `/me/preferences` |
| KYC | `/api/v1/kyc` | `/submit`, `/status`, `/upload-document` |
| Wallet & Transfers | `/api/v1/wallets`, `/api/v1/transfers` | CRUD, `/{id}/balance`, `/{id}/deposit`, `/{id}/withdraw`, `/p2p`, `/wallet` |
| Trading & Market Data | `/api/v1/orders`, `/api/v1/market` | `place`, `cancel`, `list`, `details`; `/ticker`, `/orderbook`, `/klines`, `/24hr` |
| Payments & Banking | `/api/v1/payments`, `/api/v1/bank-accounts` | `/card`, `/bank-transfer`, `/sepa`, `/swift`; CRUD, `/beneficiaries` |
| Admin, Security & Risk | `/api/v1/{admin,security,risk,reports,audit,analytics}` | `/users`, `/kyc`, `/events`, `/alerts`, `/assess`, `/scores`, `/financial`, `/logs`, `/platform` |
