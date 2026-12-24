# `oenexa-risk-engine` — Developer Notes

Real-time pre-trade, withdrawal, and margin health risk scoring engine backed by Redis and Kafka event consumption.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8094}` |
| **Base Package** | `org.oenexa.risk` |
| **Cache / Bus** | Redis (`${REDIS_HOST}:${REDIS_PORT}`), Apache Kafka (`${SPRING_KAFKA_BOOTSTRAP_SERVERS}`) |
| **Migrations** | `V1__init_risk_schema.sql` (`risk_assessments`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-risk-engine.md) • [Development Plan](../docs/module-plans/oenexa-risk-engine-plan.md) |

---

## Key Components

- **Controller:** `RiskController` (`/api/v1/risk`) — `POST /transaction`, `POST /withdrawal`, `POST /margin-health`, `GET /metrics`.
- **Service:** `RiskScoringService` / `RiskScoringServiceImpl`.
- **Models:** `RiskAssessment`, `MarginHealthReport`, `RiskLevel`, `RiskRecommendation`.
- **Kafka Consumer:** `RiskEventConsumer` listening on `${oenexa.kafka.topics.risk-events:oenexa.risk.events}` (group `${spring.kafka.consumer.group-id:oenexa-risk-group}`, `autoStartup` controlled by `${oenexa.kafka.risk.enabled:false}`).

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `SPRING_KAFKA_BOOTSTRAP_SERVERS`, `REDIS_HOST`, `REDIS_PORT`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`, `oenexa.kafka.risk.enabled`, `oenexa.kafka.topics.risk-events`.
- **Security:** `/api/v1/risk/**` requires authentication; `/actuator/health/**`, `/health`, and `SecurityConstants.PUBLIC_URLS` are permitted.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-risk-engine:test :oenexa-risk-engine:jacocoTestReport :oenexa-risk-engine:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-risk-engine:bootRun
```
