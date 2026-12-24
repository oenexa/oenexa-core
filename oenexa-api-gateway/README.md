# `oenexa-api-gateway` — Developer Notes

Central Spring Cloud Gateway edge router handling CORS, Redis-backed rate limiting on auth routes, JWT validation, regional metadata injection, request correlation logging, and Resilience4j circuit breaking across backend microservices.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Reactive Spring Cloud Gateway Service |
| **Default Port** | `8080` (`SERVER_PORT`) |
| **Base Package** | `org.oenexa.gateway` |
| **Depends On** | `:oenexa-common`, `:oenexa-security-common`, Redis 8, Resilience4j |
| **Docker Compose** | `Dockerfile.gateway` (`docker-compose.prod.yml` service `api-gateway`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-api-gateway.md) • [Development Plan](../docs/module-plans/oenexa-api-gateway-plan.md) |

---

## Key Components

- `ApiGatewayApplication.java` — Spring Boot entrypoint.
- `config/GatewayConfig.java` — gateway routing/filter configuration.
- `config/RateLimiterConfig.java` — defines `ipKeyResolver` bean used by `RequestRateLimiter`.
- `filter/JwtValidationFilter.java` — edge JWT verification and identity header propagation.
- `filter/RegionMetadataFilter.java` — attaches regional routing metadata.
- `filter/RequestLoggingFilter.java` — correlation and access logging.

---

## Route Table (`application.yml`)

| Route ID | Path Predicate | Default Target URI | Env Override |
| :--- | :--- | :--- | :--- |
| `jwks-discovery` | `/.well-known/**` | `http://localhost:8081` | `IDENTITY_SERVICE_URI` |
| `identity-service` | `/api/v1/auth/**` (Redis rate limited) | `http://localhost:8081` | `IDENTITY_SERVICE_URI` |
| `user-service` | `/api/v1/users/**` | `http://localhost:8082` | `USER_SERVICE_URI` |
| `kyc-service` | `/api/v1/kyc/**` | `http://localhost:8083` | `KYC_SERVICE_URI` |
| `asset-service` | `/api/v1/assets/**`, `/api/v1/admin/assets/**` | `http://localhost:8084` | `ASSET_SERVICE_URI` |
| `trading-service` | `/api/v1/trades/**`, `/api/v1/margin/**`, `/api/v1/futures/**` | `http://localhost:8085` | `TRADING_SERVICE_URI` |
| `payment-service` | `/api/v1/payments/**` | `http://localhost:8087` | `PAYMENT_SERVICE_URI` |
| `security-service` | `/api/v1/security/**` | `http://localhost:8088` | `SECURITY_SERVICE_URI` |
| `notification-service` | `/api/v1/notifications/**` | `http://localhost:8089` | `NOTIFICATION_SERVICE_URI` |
| `reporting-service` | `/api/v1/reports/**` | `http://localhost:8090` | `REPORTING_SERVICE_URI` |
| `audit-service` | `/api/v1/audit/**` | `http://localhost:8091` | `AUDIT_SERVICE_URI` |
| `admin-service` | `/api/v1/admin/**` | `http://localhost:8093` | `ADMIN_SERVICE_URI` |
| `risk-engine` | `/api/v1/risk/**` | `http://localhost:8094` | `RISK_ENGINE_URI` |
| `analytics-service` | `/api/v1/analytics/**` | `http://localhost:8095` | `ANALYTICS_SERVICE_URI` |
| `banking-service` | `/api/v1/bank-accounts/**`, `/api/v1/beneficiaries/**` | `http://localhost:8096` | `BANKING_SERVICE_URI` |
| `exchange-integration-service` | `/api/v1/exchanges/**`, `/api/v1/bots/**`, `/api/v1/copy-trading/**`, `/api/v1/ai-assistant/**` | `http://localhost:8097` | `EXCHANGE_INTEGRATION_SERVICE_URI` |
| `liquidity-service` | `/api/v1/liquidity/**` | `http://localhost:8098` | `LIQUIDITY_SERVICE_URI` |
| `market-data-service` | `/api/v1/market/**` | `http://localhost:8099` | `MARKET_DATA_SERVICE_URI` |
| `wallet-service` | `/api/v1/wallets/**`, `/api/v1/transfers/**`, `/api/v1/admin/custody/**` | `http://localhost:8100` | `WALLET_SERVICE_URI` |
| `oms-service` | `/api/v1/orders/**` | `http://localhost:8101` | `OMS_SERVICE_URI` |
| `settlement-service` | `/api/v1/settlement/**` | `http://localhost:8102` | `SETTLEMENT_SERVICE_URI` |
| `ledger-service` | `/api/v1/ledger/**`, `/api/v1/admin/ledger/**` | `http://localhost:8103` | `LEDGER_SERVICE_URI` |
| `portfolio-service` | `/api/v1/portfolio/**` | `http://localhost:8104` | `PORTFOLIO_SERVICE_URI` |
| `withdrawal-service` | `/api/v1/withdrawals/**` | `http://localhost:8105` | `WITHDRAWAL_SERVICE_URI` |
| `blockchain-monitoring-service` | `/api/v1/monitoring/**`, `/api/v1/deposits/**` | `http://localhost:8106` | `BLOCKCHAIN_MONITORING_SERVICE_URI` |
| `ai-core-service` | `/api/v1/ai/**` (rewritten to `/api/v1/**`) | `http://localhost:8110` | `AI_CORE_URI` |
| `oengo-api-service` | `/api/v1/oengo/**` (rewritten to `/api/**`) | `http://localhost:3001` | `OENGO_API_URI` |
| `chain-rpc-service` | `/api/v1/chain/**` (StripPrefix=3) | `http://localhost:8545` | `CHAIN_NODE_URI` |

---

## Configuration & Gotchas

- **Environment Variables:** `SERVER_PORT` (`8080`), `REDIS_HOST` (`localhost`), `REDIS_PORT` (`6379`), `CORS_ALLOWED_ORIGIN_PATTERNS`, `AUTH_RATE_LIMIT_REPLENISH` (`10`), `AUTH_RATE_LIMIT_BURST` (`20`), and per-route `*_URI` variables.
- **Route Ordering & Path Notes:**
  - `/api/v1/admin/assets/**`, `/api/v1/admin/ledger/**`, and `/api/v1/admin/custody/**` are declared before the catch-all `/api/v1/admin/**` (`admin-service`). Keep specific admin routes above `admin-service`.
  - Notice `trading-service` matches `/api/v1/trades/**`, while `oenexa-trading-service` currently serves spot orders on `/api/v1/trading/orders` (and listens on `:8084` unless `PORT=8085` is set).
  - `banking-service` route matches `/api/v1/bank-accounts/**,/api/v1/beneficiaries/**`, while `BankingController` is mapped at `/api/v1/banking`. Check route alignment before testing via gateway.
- **Actuator:** `health,info,metrics,prometheus` exposed via `management.endpoints.web.exposure.include`.

---

## Build, Test & Run

```powershell
# Run tests + JaCoCo verification
.\gradlew.bat :oenexa-api-gateway:test :oenexa-api-gateway:jacocoTestReport :oenexa-api-gateway:jacocoTestCoverageVerification

# Run locally (requires Redis for rate limiter)
.\gradlew.bat :oenexa-api-gateway:bootRun
```
