# Module Development Plan: `oenexa-exchange-integration-service`

**Role:** Trading Platform — Multi-Exchange Connectors, 24/7 Self-Hosted Bitget Spot Grid Bots, Copy Trading & AI Assistant  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot 4.1.0`)  

## 1. Package-by-Feature Repository Inventory
- **`common/model/` (3):** `ExchangeId`, `OrderSide`, `OrderType`
- **`config/` (1):** `SecurityConfig`
- **`messaging/kafka/` (2):** `ExchangeEventPublisher`, `KafkaExchangeEventPublisher`
- **`resilience/` (4):** `BreakerState`, `VenueCircuitMetrics`, `KillSwitchAuditEntry`, `ExchangeCircuitBreakerAndKillSwitchService`
- **`connector/` & `connector/venue/` (11):** `ExchangeConnector`, `ExchangeConnectorRegistry`, `AbstractExchangeConnector` + 8 venue adapters (`BitgetConnector`, `BinanceConnector`, `OkxConnector`, `BybitConnector`, `KrakenConnector`, `CoinbaseConnector`, `KuCoinConnector`, `BitstampConnector`)
- **`market/` (10):** `ExchangeMarketController`, `ExchangeMarketService`, `ExchangeAccountEntity`, `ExchangeAccountStatus`, `ExchangeAccountRepository`, 5 market DTOs
- **`credentials/` (7):** `ExchangeCredentialsController`, `ExchangeCredentialsService`, `ExchangeCredentialsEntity`, `ExchangeCredentialsStatus`, `ExchangeCredentialsRepository`, 2 credential DTOs
- **`trading/` (8):** `ExchangeTradeController`, `ExchangeTradeService`, `ExchangeOrderEntity`, `ExchangeOrderStatus`, `ExchangeOrderRepository`, 3 trading DTOs
- **`gridbot/` (25):** `GridBotController`, 5 DTOs, 3 enums, 4 JPA entities, 4 repositories, 3 persistence classes (`GridBotPersistenceStore`, `JpaGridBotPersistenceStore`, `GridBotStateMapper`), 5 engine classes (`GridBotEngineService`, `GridBotOrderReconciler`, `GridBotValidator`, `GridBotState`, `MutableGridLevel`)
- **`copytrading/` (8):** `CopyTradingController`, `CopyTradingService`, 6 DTOs
- **`assistant/` (5):** `AiTradingAssistantController`, `AiTradingAssistantService`, 3 DTOs
- **Database Migrations (2):** `V1__init_exchange_schema.sql`, `V2__grid_bot_24x7_persistence.sql`
- **Test Suites (13):** Zero-Mockito BDD/TDD unit, local HTTP stub, and H2 Spring Boot integration suites organized by feature

## 2. Completed Baseline, 24/7 Hardening & Feature Modularization
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Full package-by-feature reorganization (`market`, `credentials`, `trading`, `gridbot`, `connector/venue`, `resilience`, `copytrading`, `assistant`, `messaging`, `config`, `common`) with modularized Grid Bot collaborators and dedicated feature services.
- [x] Zero-Mockito BDD/TDD unit & integration test suites achieving 100% JaCoCo coverage.
- [x] Flyway SQL migrations (`V1__init_exchange_schema.sql`, `V2__grid_bot_24x7_persistence.sql`) and JPA-backed Grid Bot persistence with automatic `@PostConstruct` restart recovery and `@PreDestroy` graceful shutdown.
- [x] `ExchangeCircuitBreakerAndKillSwitchService` wired into `GridBotEngineService` with SHA3-256 tamper-evident audit logs and `/api/v1/bots/circuit-breaker` endpoint.
- [x] `BitgetConnector` hardened with strict live pricing (`getLivePriceStrict`), `/api/v2/spot/trade/orderInfo` live order-status reconciliation, AES-256-GCM vault credential decryption, fixed balance field mapping, and Bitget seeded in `ExchangeMarketService`.
- [x] UTC-day rolling `maxDailyLossUsdt` guard and `docker-compose.prod.yml` 24/7 healthcheck / graceful shutdown / Bitget safety env wiring.

## 3. Verification Gate
```powershell
.\gradlew.bat :oenexa-exchange-integration-service:test :oenexa-exchange-integration-service:jacocoTestReport :oenexa-exchange-integration-service:jacocoTestCoverageVerification
```
