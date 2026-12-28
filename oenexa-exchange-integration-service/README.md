# `oenexa-exchange-integration-service` — Developer Notes

Multi-exchange adapter layer (Bitget Spot v2, Binance, OKX, Bybit, Kraken, Coinbase, KuCoin, Bitstamp), encrypted AES-256-GCM API credential vault, 24/7 Self-Hosted Bitget Spot Grid Trading Bot Engine, Copy Trading, and AI Trading Assistant.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service (Java 25 / Spring Boot 4.1.0) |
| **Default Port** | `${SERVER_PORT:8097}` |
| **Base Package** | `org.oenexa.exchange` |
| **Database** | MySQL (`${DB_NAME:oenexa_exchange_db}` via `${DB_HOST}:${DB_PORT}`), Flyway `${FLYWAY_ENABLED:false}` (`true` in prod compose), `ddl-auto: validate` |
| **Event Bus** | Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `exchange-integration-group`) |
| **Docker Compose** | `Dockerfile.exchange` (`docker-compose.prod.yml` service `exchange-integration-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-exchange-integration-service.md) • [Development Plan](../docs/module-plans/oenexa-exchange-integration-service-plan.md) |

---

## Key Components

- **Controllers:**
  - `ExchangeMarketController` (`/api/v1/exchanges`) — `GET /status`, `/{exchangeId}/status`, `/{exchangeId}/ticker/{symbol}`, `/{exchangeId}/orderbook/{symbol}`, `/{exchangeId}/price/{symbol}`, `/{exchangeId}/trades/{symbol}`.
  - `ExchangeTradeController` (`/api/v1/exchanges`) — `POST /{exchangeId}/orders`, `DELETE /{exchangeId}/orders/{exchangeOrderId}`, `GET /{exchangeId}/balances`.
  - `ExchangeCredentialsController` (`/api/v1/exchanges/credentials`) — `POST /`, `POST /{credentialsId}/validate`, `GET /` (`ROLE_ADMIN`).
  - `GridBotController` (`/api/v1/bots`) — `GET /status`, `GET /circuit-breaker`, `GET /`, `POST /`, `GET /{id}`, `POST /{id}/start|pause|stop|tick|reconcile`, `DELETE /{id}`, `POST /kill-switch`.
  - `CopyTradingController` (`/api/v1/copy-trading`) & `AiTradingAssistantController` (`/api/v1/ai-assistant`).
- **Connectors (`org.oenexa.exchange.connector`):** `ExchangeConnectorRegistry`, `AbstractExchangeConnector`, `BitgetConnector` (Bitget Spot v2 HMAC-SHA256, AES-256-GCM vault credential decryption, strict live price lookup, `/api/v2/spot/trade/orderInfo` reconciliation, fail-closed `BITGET_LIVE_TRADING_ENABLED` gate), `BinanceConnector`, `OkxConnector`, `BybitConnector`, `KrakenConnector`, `CoinbaseConnector`, `KuCoinConnector`, `BitstampConnector`.
- **Services:**
  - `ExchangeIntegrationService` / `Impl` (seeds all 8 exchanges including Bitget; requires configured `EXCHANGE_ENCRYPTION_KEY`; fails closed when missing).
  - `GridBotEngineService` (JPA-persisted 24/7 Bitget Spot Grid Engine backed by `JpaGridBotPersistenceStore`, automatic `@PostConstruct` restart recovery, `@PreDestroy` graceful shutdown, `ExchangeCircuitBreakerAndKillSwitchService` integration, live pending-order reconciliation, UTC-day rolling daily-loss guard).
  - `ExchangeCircuitBreakerAndKillSwitchService` (venue circuit breaker + SHA3-256 tamper-evident kill-switch audit logs).
  - `CopyTradingService`, `AiTradingAssistantService`.
- **Kafka Producer:** `KafkaExchangeEventPublisher` -> `EventTopics.TOPIC_EXCHANGE_EVENTS` (`exchange-events`).
- **Migrations:**
  - `V1__init_exchange_schema.sql` (`exchange_orders`).
  - `V2__grid_bot_24x7_persistence.sql` (`exchange_accounts`, `exchange_credentials`, `grid_bots`, `grid_bot_levels`, `grid_bot_fills`, `bot_engine_state`).

---

## 24/7 Self-Hosted Operational Guarantees

- **Restart Recovery:** All bots, grid levels, pending Bitget order IDs, fills, PnL, and kill-switch state persist to MySQL (`grid_bots`, `grid_bot_levels`, `grid_bot_fills`, `bot_engine_state`). On startup, `RUNNING` bots automatically resume; persisted kill-switch state stays engaged fail-closed; `LIVE` bots fail closed to `PAUSED` if `BITGET_LIVE_TRADING_ENABLED` is `false`.
- **No Phantom Fills:** Resting Bitget LIMIT orders (`NEW` / `PARTIALLY_FILLED`) store `pendingOrderId` on the grid level and are reconciled via `/api/v2/spot/trade/orderInfo` before updating inventory, realized PnL, or counter-levels.
- **Strict Live Pricing:** In `LIVE` mode, `BitgetConnector.getLivePriceStrict()` refuses cross-exchange or static price fallbacks; Bitget API outages skip the tick and increment the venue circuit breaker.
- **Graceful Shutdown:** `server.shutdown=graceful` (30s phase timeout), scheduler termination wait (20s), and Docker `stop_grace_period: 35s` with `/actuator/health` healthcheck.

---

## Configuration & Environment Variables

- **Required Secrets (Fail-Closed):** `EXCHANGE_ENCRYPTION_KEY` (`oenexa.exchange.encryption-key`), `JWT_SECRET`.
- **Bitget Safety Gates:** `BITGET_API_KEY`, `BITGET_API_SECRET`, `BITGET_PASSPHRASE`, `BITGET_BASE_URL` (default `https://api.bitget.com`), `BITGET_DEMO_MODE` (`true` by default), `BITGET_LIVE_TRADING_ENABLED` (`false` by default — fail-closed).
- **24/7 Scheduler & Circuit Breaker:** `BOT_TICK_INTERVAL_MS` (default `5000`), `BOT_SCHEDULER_POOL_SIZE` (default `4`), `EXCHANGE_BREAKER_FAILURE_THRESHOLD` (default `5`), `EXCHANGE_BREAKER_OPEN_DURATION_SECONDS` (default `30`).
- **Grid Bot Bounds:** `oenexa.bot.grid.min-grids`, `max-grids`, `min-investment`, `max-investment`.
- **Connector Overrides:** `oenexa.exchange.binance-api-url`, `coinbase-api-url`, `kraken-api-url`, `price-cache-ttl-ms`, `default-fee-rate`, `default-spread-ratio`.
- **Infra:** `SERVER_PORT`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `FLYWAY_ENABLED`, `KAFKA_BOOTSTRAP_SERVERS`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.

---

## Build, Test & Verification Gate

```powershell
.\gradlew.bat :oenexa-exchange-integration-service:test :oenexa-exchange-integration-service:jacocoTestReport :oenexa-exchange-integration-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-exchange-integration-service:bootRun
```
