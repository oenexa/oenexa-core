# OENEXA Core — Architecture, Modules & Port Map

> Part of the [OENEXA Core Development Process Guides](./README.md).

## 1. Architectural Invariants

| Principle | Implementation |
| :--- | :--- |
| **DDD Bounded Contexts** | 17 independent service/library modules in Gradle (`settings.gradle.kts`, 19 total subprojects) |
| **Database per Service** | Zero shared schemas; isolated MySQL 9+ DBs per service |
| **Async Event Mesh** | Apache Kafka 4+ domain events with typed `BaseEvent`/`DomainEvent` contracts |
| **Edge & Resilience** | Single API Gateway (`:8080` JWT validation), Resilience4j circuit breakers, Prometheus/Grafana/ELK/Jaeger |

## 2. System Topology & Dependency Graph

```mermaid
flowchart LR
    Clients["Web / Mobile / Admin / REST-WS"] --> GW["API Gateway (:8080, JWT + Rate Limit)"]
    GW --> Services["15 Microservices (:8081–:8096)"]
    Services --> Data["MySQL 9 (10 DBs) | Redis 8 | Kafka 4 | Elasticsearch 8"]
```

- **Compile-Time Library Dependencies:** `oenexa-common` $\to$ `oenexa-security-common` $\to$ all services (except `oenexa-matching-engine` & `API Gateway` Routing, which depend only on `oenexa-common`).
- **Key Runtime Interactions (REST / Kafka):**
  - `Identity` $\to$ `Notification` (OTP), `Security` (device), `Risk` (login) | `KYC` $\to$ `Security` (AML), `Wallet` (auto-provision)
  - `Wallet` $\to$ `Risk`, `Security`, `Banking` (ledger) | `Trading` $\to$ `Wallet` (fund lock), `Matching Engine`
  - `Matching Engine` $\to$ `Wallet` (settlement), `Market Data` (ticks) | `ALL` $\to$ `Notification`, `Audit`, `Analytics`

## 3. Module Inventory & Port Allocation

| Port | Module | Responsibility |
| :--- | :--- | :--- |
| — | `oenexa-common` | Shared entities, `ApiResponse<T>`, exceptions, crypto/validation utils, enums, events |
| — | `oenexa-security-common` | Shared `JwtTokenProvider`, filters, `UserPrincipal`, `@CurrentUser` |
| `8080` | `oenexa-api-gateway` | Spring Cloud Gateway, JWT validation, rate limiting, routing |
| `8081` | `oenexa-identity-service` | Spring Auth Server, OAuth2, OTP, MFA, sessions |
| `8082` | `oenexa-user-service` | User profiles & preferences |
| `8083` | `oenexa-kyc-service` | KYC/AML document & sanctions screening |
| `8084` | `oenexa-wallet-service` | 7 wallet types, deposits, withdrawals, P2P transfers |
| `8085` | `oenexa-trading-service` | Order management (Spot/Margin/Futures) + WebSocket |
| `8086` | `oenexa-matching-engine` | High-throughput Price-Time FIFO matching |
| `8087` | `oenexa-payment-service` | Card/SEPA/ACH payment processing |
| `8088` | `oenexa-security-service` | Anomaly & fraud ML detection |
| `8089` | `oenexa-notification-service` | Email/SMS/Push dispatch |
| `8090` | `oenexa-reporting-service` | Financial/tax/compliance exports |
| `8091` | `oenexa-audit-service` | Immutable compliance audit trails |
| `8092` | `oenexa-market-data-service` | Tickers, orderbook depth, OHLCV + Redis |
| `8093` | `oenexa-admin-service` | Platform administration & KYC review |
| `8094` | `oenexa-risk-engine` | Real-time pre-trade/withdrawal risk scoring |
| `8095` | `oenexa-analytics-service` | Platform & revenue telemetry (Elasticsearch) |
| `8096` | `oenexa-banking-service` | IBAN validation, wire settlements, double-entry ledger |
