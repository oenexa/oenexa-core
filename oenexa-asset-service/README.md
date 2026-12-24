# `oenexa-asset-service` — Developer Notes

Authoritative catalog of supported digital assets, blockchain networks, token contracts, market stats, deposit/withdrawal validation rules, and fee schedules.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8084}` (mapped to host `8086:8084` in `docker-compose.prod.yml`) |
| **Base Package** | `org.oenexa.asset` |
| **Database** | MySQL (`${MYSQL_DB:asset_db}` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: ${SPRING_JPA_HIBERNATE_DDL_AUTO:validate}` |
| **Event Bus** | Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `asset-service`) |
| **Docker Compose** | `Dockerfile.asset` (`docker-compose.prod.yml` service `asset-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-asset-service.md) • [Development Plan](../docs/module-plans/oenexa-asset-service-plan.md) |

---

## Key Components

- **Controllers:**
  - `AssetController` (`/api/v1/assets`, `/api/assets`) — public read/search/market stats & deposit/withdrawal validation.
  - `AdminAssetController` (`/api/v1/admin/assets`) — asset onboarding, enable/disable, contracts, networks, fee schedules, import sync (`ROLE_ADMIN`).
- **Services:** `AssetService` / `AssetServiceImpl`, `AssetCatalogQueryService`, `AssetDiscoveryService` / `Impl`, `CoinMarketDataService` / `Impl` (configurable `oenexa.asset.price-cache-ttl-ms`, `oenexa.asset.binance-api-url`, `oenexa.asset.tracked-symbols`), `AssetMasterCatalog`, `DynamicAssetListingService`, `AssetSupplySyncScheduler`, `AssetConfigurationHelper`, `AssetQueryHelper`, `AssetResponseMapper`, `AssetSyncPersistenceHelper`.
- **Entities & Migrations:** 16 entities (`AssetEntity`, `BlockchainNetworkEntity`, `AssetNetworkEntity`, `AssetContractEntity`, `FeeScheduleEntity`, `AssetMarketStatsEntity`, `AssetSupplyEntity`, `AssetExchangeListingEntity`, `AssetCategoryEntity`, `AssetTagEntity`, `AssetSocialLinkEntity`, `AssetProjectDetailsEntity`, `AssetRankingEntity`, `AssetHistoryEntity`, `AssetWalletSupportEntity`, `AssetStatus`) and `V1__init_asset_schema.sql` (`digital_assets`).
- **Kafka Producer:** `KafkaAssetEventPublisher` -> `EventTopics.TOPIC_ASSET_EVENTS` (`asset-events`).

---

## REST Endpoints

- **Public `GET` (`permitAll`):** `/api/v1/assets` (and `/api/assets`): `/`, `/active`, `/markets`, `/trending`, `/gainers`, `/losers`, `/search`, `/networks`, `/contracts`, `/market-cap`, `/coins`, `/coins/{symbol}`, `/{id}`, `/{symbol}`, `/{symbol}/networks`, `/{symbol}/fees`.
- **Authenticated `POST`:** `/api/v1/assets/{symbol}/validate-deposit`, `/api/v1/assets/{symbol}/validate-withdrawal`.
- **Admin (`ROLE_ADMIN`):** `/api/v1/admin/assets` (`POST /`, `PATCH /{symbol}/enable|disable|deposit|withdrawal|trading`, `PUT /{symbol}/contracts|metadata|fees`, `POST /{symbol}/networks`, `PATCH /{symbol}/networks/{blockchain}/deposit|withdrawal`, `GET /listings`, `GET /stats`, `POST /import/sync`).

---

## Configuration & Gotchas

- **Port Collisions:** Default `SERVER_PORT` (`8084`) matches `oenexa-trading-service`'s default `PORT` (`8084`). Override `SERVER_PORT` when booting both locally without containers.
- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_DB`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FLYWAY_ENABLED`, `SPRING_JPA_HIBERNATE_DDL_AUTO`, `KAFKA_BOOTSTRAP_SERVERS`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-asset-service:test :oenexa-asset-service:jacocoTestReport :oenexa-asset-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-asset-service:bootRun
```
