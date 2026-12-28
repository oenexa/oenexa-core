# oenexa-exchange-integration-service — Exchange adapters and 24/7 bots

**Module type** Java service (Java 25 / Spring Boot 4.1.0)

## Responsibility

Provides a modular, package-by-feature multi-exchange integration platform with 8 Tier-1 venue connectors (including Bitget Spot v2 with HMAC-SHA256 signing, AES-256-GCM vault credential decryption, strict live pricing, and order-status reconciliation), encrypted credentials management, spot trading, a persistent 24/7 Bitget Spot Grid Bot Engine, Copy Trading, and an AI Trading Assistant.

## Feature Modules (`org.oenexa.exchange`)

1. **`market/`** — `ExchangeMarketService` seeds all 8 default exchanges (including Bitget Spot v2) when `exchange_accounts` is empty and serves venue statuses, tickers, order books, prices, and recent trades via `ExchangeMarketController`.
2. **`credentials/`** — `ExchangeCredentialsService` encrypts API keys/secrets/passphrases with AES-256-GCM (failing closed if `EXCHANGE_ENCRYPTION_KEY` is missing), validates credentials via venue connectors, and masks responses (`ROLE_ADMIN`).
3. **`trading/`** — `ExchangeTradeService` routes spot orders, cancellations, and balance queries through `ExchangeConnectorRegistry`, persists order state, and emits Kafka events via `messaging/kafka/`.
4. **`connector/` & `connector/venue/`** — Shared `ExchangeConnector` SPI, `AbstractExchangeConnector`, `ExchangeConnectorRegistry`, and 8 venue adapters (`BitgetConnector`, `BinanceConnector`, `CoinbaseConnector`, `KrakenConnector`, `OkxConnector`, `BybitConnector`, `KuCoinConnector`, `BitstampConnector`).
5. **`gridbot/`** — Split into `controller/`, `dto/`, `model/`, `entity/`, `repository/`, `persistence/` (`GridBotPersistenceStore`, `JpaGridBotPersistenceStore`, `GridBotStateMapper`), and `engine/` (`GridBotEngineService`, `GridBotOrderReconciler`, `GridBotValidator`, `GridBotState`, `MutableGridLevel`). On startup (`@PostConstruct`), automatically recovers persisted bots and kill-switch state fail-closed.
6. **`resilience/`** — `ExchangeCircuitBreakerAndKillSwitchService` tracks venue failures and records SHA3-256 tamper-evident kill-switch audit logs (`GET /api/v1/bots/circuit-breaker`).
7. **`copytrading/` & `assistant/`** — Independent feature packages for lead-trader replication (`/api/v1/copy-trading`) and microstructure-driven AI trade recommendations (`/api/v1/ai-assistant`).

## Dependencies and behavior

- Paper/Demo mode is the default; `LIVE` mode is strictly fail-closed until Bitget API credentials and `BITGET_LIVE_TRADING_ENABLED=true` are configured.
- In `LIVE` mode, `BitgetConnector.getLivePriceStrict()` refuses cross-exchange or static price fallbacks, and resting LIMIT orders are reconciled via `/api/v2/spot/trade/orderInfo` before booking inventory or PnL.

## Code references

- [ExchangeMarketService.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/market/service/ExchangeMarketService.java)
- [ExchangeCredentialsService.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/credentials/service/ExchangeCredentialsService.java)
- [ExchangeTradeService.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/trading/service/ExchangeTradeService.java)
- [BitgetConnector.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/connector/venue/BitgetConnector.java)
- [GridBotEngineService.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/gridbot/engine/GridBotEngineService.java)
- [GridBotOrderReconciler.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/gridbot/engine/GridBotOrderReconciler.java)
- [JpaGridBotPersistenceStore.java](../../oenexa-exchange-integration-service/src/main/java/org/oenexa/exchange/gridbot/persistence/JpaGridBotPersistenceStore.java)

[Module index](README.md)
