# oenexa-exchange-integration-service — Exchange adapters and 24/7 bots

**Module type** Java service (Java 25 / Spring Boot 4.1.0)

## Responsibility

Provides a common interface to multi-exchange connectors (including Bitget Spot v2 with HMAC-SHA256 signing, AES-256-GCM vault credential decryption, strict live pricing, and order status reconciliation) and runs a persistent, restart-safe 24/7 Bitget Spot Grid Bot Engine.

## How it works

1. `ExchangeIntegrationServiceImpl` loads account records and seeds all 8 default exchanges (including Bitget Spot v2) when the account repository is empty.
2. Ticker, order book, price, and trade endpoints select a connector from `ExchangeConnectorRegistry` and delegate the request.
3. `GridBotEngineService` persists bot configs, grid levels (including `pendingOrderId` for resting Bitget orders), fills, UTC daily PnL, and kill-switch state via `JpaGridBotPersistenceStore` (`V2__grid_bot_24x7_persistence.sql`). On startup (`@PostConstruct`), it automatically recovers persisted state, restores active kill switches fail-closed, pauses LIVE bots if live trading is disabled, and resumes eligible `RUNNING` bots on the scheduled tick loop.
4. `ExchangeCircuitBreakerAndKillSwitchService` tracks Bitget venue failures and records SHA3-256 tamper-evident kill-switch audit logs, exposed via `GET /api/v1/bots/circuit-breaker`.

## Dependencies and behavior

- Paper/Demo mode is the default; `LIVE` mode is strictly fail-closed until Bitget API credentials and `BITGET_LIVE_TRADING_ENABLED=true` are configured.
- In `LIVE` mode, `BitgetConnector.getLivePriceStrict()` refuses cross-exchange or static price fallbacks, and resting LIMIT orders are reconciled via `/api/v2/spot/trade/orderInfo` before booking inventory or PnL.

## Code references

- [ExchangeIntegrationServiceImpl.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/service/ExchangeIntegrationServiceImpl.java)
- [BitgetConnector.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/connector/BitgetConnector.java)
- [GridBotEngineService.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/bot/GridBotEngineService.java)
- [JpaGridBotPersistenceStore.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/bot/JpaGridBotPersistenceStore.java)

[Module index](README.md)
