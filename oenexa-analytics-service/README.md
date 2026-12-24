# `oenexa-analytics-service` — Developer Notes

Platform KPIs, multi-region analytics, trading volume metrics, and single-currency period revenue rollups backed by MySQL and Elasticsearch.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8095}` |
| **Base Package** | `org.oenexa.analytics` |
| **Database** | MySQL (`analytics_db` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}` |
| **Search** | Elasticsearch (`${ELASTICSEARCH_URIS}`) |
| **Migrations** | `V1__init_analytics_schema.sql` (`platform_metric_rollups`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-analytics-service.md) • [Development Plan](../docs/module-plans/oenexa-analytics-service-plan.md) |

---

## Key Components

- **Controller:** `AnalyticsController` (`/api/v1/analytics`) — `GET /platform`, `GET /volume`, `GET /volume/{symbol}`, `GET /revenue`, `GET /overview`, `POST /ingest/trade`, `POST /ingest/revenue`.
- **Services:** `AnalyticsService` / `AnalyticsServiceImpl` (enforces single-currency revenue period integrity; blank currency defaults to `USDT`), `MultiRegionKpiService`.
- **Entities & Repositories:** `PlatformDailyMetricEntity`, `RevenueMetricEntity`, `TradingVolumeMetricEntity` and their JPA repositories.

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `DB_USER`, `MYSQL_PASSWORD`, `FLYWAY_ENABLED`, `ELASTICSEARCH_URIS`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.
- **Security:** `POST /api/v1/analytics/ingest/**` requires `ROLE_ADMIN`; `GET /api/v1/analytics/**` requires authentication; `/actuator/health/**`, `/health`, `/actuator/info`, and `SecurityConstants.PUBLIC_URLS` are permitted.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-analytics-service:test :oenexa-analytics-service:jacocoTestReport :oenexa-analytics-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-analytics-service:bootRun
```
