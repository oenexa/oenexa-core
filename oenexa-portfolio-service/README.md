# `oenexa-portfolio-service` — Developer Notes

Tracks user asset positions, FIFO trade lots, realized/unrealized PnL, asset allocation, and portfolio performance metrics.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8104}` |
| **Base Package** | `org.oenexa.portfolio` |
| **Database** | MySQL (`${DB_NAME:oenexa_portfolio_db}` via `${DB_HOST}:${DB_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: validate` |
| **Event Bus** | Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `portfolio-service-group`) |
| **Docker Compose** | `Dockerfile.portfolio` (`docker-compose.prod.yml` service `portfolio-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-portfolio-service.md) • [Development Plan](../docs/module-plans/oenexa-portfolio-service-plan.md) |

---

## Key Components

- **Controller:** `PortfolioController` (`/api/v1/portfolio`) — `GET /summary/{userId}`, `GET /positions/{userId}`, `GET /positions/{userId}/{symbol}`, `POST /trades/record`, `GET /performance/{userId}`.
- **Services:** `PortfolioService` / `PortfolioServiceImpl`, `DynamicPortfolioPriceClient`.
- **Entities & Migrations:** `PortfolioPositionEntity`, `PortfolioLotEntity`, and `V1__init_portfolio_schema.sql` (`portfolio_positions`).
- **Kafka Producer:** `KafkaPortfolioEventPublisher` -> `EventTopics.TOPIC_PORTFOLIO_EVENTS` (`portfolio-events`: `PORTFOLIO_UPDATED`, `PORTFOLIO_POSITION_CHANGED`).

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `FLYWAY_ENABLED`, `KAFKA_BOOTSTRAP_SERVERS`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.
- **Security:** All `/api/v1/portfolio/**` routes require authentication (`SecurityConfig`).

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-portfolio-service:test :oenexa-portfolio-service:jacocoTestReport :oenexa-portfolio-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-portfolio-service:bootRun
```
