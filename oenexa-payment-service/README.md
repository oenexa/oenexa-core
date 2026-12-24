# `oenexa-payment-service` — Developer Notes

Fiat payment rails, card/SEPA/ACH payment initiation, fee calculation, authorization, capture, and refund lifecycle service.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8087}` |
| **Base Package** | `org.oenexa.payment` |
| **Database** | MySQL (`payment_db` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: ${SPRING_JPA_HIBERNATE_DDL_AUTO:validate}` |
| **Cache / Bus** | Redis (`${REDIS_HOST}:${REDIS_PORT}`), Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `payment-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-payment-service.md) • [Development Plan](../docs/module-plans/oenexa-payment-service-plan.md) |

---

## Key Components

- **Controller:** `PaymentController` (`/api/v1/payments`) — `POST /initiate`, `POST /fee/calculate`, `GET /{uuid}`, `GET /user/{userId}`, `POST /{uuid}/capture`, `POST /{uuid}/refund`.
- **Service:** `PaymentService` / `PaymentServiceImpl`.
- **Entities & Migrations:** `PaymentEntity`, `PaymentMethodEntity`, `PaymentRepository`, and `V1__init_payment_schema.sql` (`payments`).
- **Security:** `PaymentSecurityConfig` (`OenexaStatelessAuthFilter`; `SecurityConstants.PUBLIC_URLS` permitted, all other endpoints authenticated).

---

## Kafka Integrations

- **Publishes:** Emits `PAYMENT_AUTHORIZED` and `PAYMENT_CAPTURED` lifecycle events (`OenexaEventEnvelope`) to `EventTopics.TOPIC_PAYMENT_EVENTS` (`payment-events`).

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FLYWAY_ENABLED`, `SPRING_JPA_HIBERNATE_DDL_AUTO`, `KAFKA_BOOTSTRAP_SERVERS`, `REDIS_HOST`, `REDIS_PORT`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-payment-service:test :oenexa-payment-service:jacocoTestReport :oenexa-payment-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-payment-service:bootRun
```
