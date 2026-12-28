# Module Development Plan: `oenexa-exchange-integration-service`

**Role:** Trading Platform — Multi-Exchange Connectors, 24/7 Self-Hosted Bitget Spot Grid Bots, Copy Trading & AI Assistant  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot 4.1.0`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (6):** `GridBotController.java`, `ExchangeCredentialsController.java`, `ExchangeMarketController.java`, `ExchangeTradeController.java`, `AiTradingAssistantController.java`, `CopyTradingController.java`
- **Services / Engines & Stores (11):** `ExchangeIntegrationServiceApplication.java`, `GridBotEngineService.java`, `GridBotModels.java`, `GridBotPersistenceStore.java`, `JpaGridBotPersistenceStore.java`, `ExchangeCircuitBreakerAndKillSwitchService.java`, `AiTradingAssistantService.java`, `CopyTradingService.java`, `ExchangeIntegrationService.java`, `ExchangeIntegrationServiceImpl.java`, `BitgetConnector.java` (+ 7 multi-exchange connectors)
- **Entities / Models (13):** 9 core exchange entities + 4 persistent Grid Bot entities (`GridBotEntity`, `GridBotLevelEntity`, `GridBotFillEntity`, `BotEngineStateEntity`)
- **Database Migrations (2):** `V1__init_exchange_schema.sql`, `V2__grid_bot_24x7_persistence.sql`
- **Test Files (10):** Zero-Mockito BDD/TDD unit, local HTTP stub, and H2 Spring Boot integration suites

## 2. Completed Baseline & 24/7 Hardening Pack
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit & integration test suite passing.
- [x] Flyway SQL migrations (`V1__init_exchange_schema.sql`, `V2__grid_bot_24x7_persistence.sql`) and JPA-backed Grid Bot persistence with automatic `@PostConstruct` restart recovery and `@PreDestroy` graceful shutdown.
- [x] `ExchangeCircuitBreakerAndKillSwitchService` wired into `GridBotEngineService` with SHA3-256 tamper-evident audit logs and `/api/v1/bots/circuit-breaker` endpoint.
- [x] `BitgetConnector` hardened with strict live pricing (`getLivePriceStrict`), `/api/v2/spot/trade/orderInfo` live order-status reconciliation, AES-256-GCM vault credential decryption, fixed balance field mapping, and Bitget seeded in `ExchangeIntegrationServiceImpl`.
- [x] UTC-day rolling `maxDailyLossUsdt` guard and `docker-compose.prod.yml` 24/7 healthcheck / graceful shutdown / Bitget safety env wiring.

## 3. Verification Gate
```powershell
.\gradlew.bat :oenexa-exchange-integration-service:test :oenexa-exchange-integration-service:jacocoTestReport :oenexa-exchange-integration-service:jacocoTestCoverageVerification
```
