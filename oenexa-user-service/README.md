# `oenexa-user-service` — Developer Notes

Manages user profiles, account preferences, and reacts to registration and KYC status updates over Kafka.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `8082` (`SERVER_PORT`) |
| **Base Package** | `org.oenexa.user` |
| **Database** | MySQL (`user_db`, default `localhost:3307`), Flyway `enabled: true`, `ddl-auto: validate` |
| **Cache / Bus** | Redis (`REDIS_HOST`), Apache Kafka (`KAFKA_BOOTSTRAP_SERVERS`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-user-service.md) • [Development Plan](../docs/module-plans/oenexa-user-service-plan.md) |

---

## Key Components

- **Controller:** `UserController` (`/api/v1/users`) — `GET /me`, `PUT /me`, `PATCH /me/preferences`.
- **Service:** `UserService` / `UserServiceImpl`.
- **Entity & Repo:** `UserProfileEntity`, `KycLevel`, `UserProfileRepository`.
- **Kafka Consumer:** `UserEventConsumer` (group `oenexa-user-service-group`).
- **Security:** `UserSecurityConfig` using `OenexaStatelessAuthFilter` (`SecurityConstants.PUBLIC_URLS` permitted; all other routes authenticated).
- **Migrations:** `src/main/resources/db/migration/V1__init_user_schema.sql` (`user_profiles`).

---

## Kafka Integrations

- **Consumes (`UserEventConsumer`):**
  - `${oenexa.kafka.topics.user-registered:identity.user.registered}` (group `${spring.kafka.consumer.group-id:oenexa-user-service-group}`) — provisions/syncs user profile on registration.
  - `${oenexa.kafka.topics.kyc-status-updated:kyc.status.updated}` (group `${spring.kafka.consumer.group-id:oenexa-user-service-group}`) — updates KYC level/status on user profile.

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT` (`8082`), `MYSQL_HOST`, `MYSQL_PORT` (`3307`), `MYSQL_USER`, `MYSQL_PASSWORD`, `SPRING_JPA_HIBERNATE_DDL_AUTO` (`validate`), `KAFKA_BOOTSTRAP_SERVERS`, `REDIS_HOST`, `JWT_SECRET`, `JWT_ISSUER` (`oenexa`), `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET` (via `oenexa.gateway.trust-secret`).
- **Tests:** Includes JUnit 5 + Cucumber BDD suites (`testImplementation(libs.bundles.cucumber)`), H2, and Testcontainers.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-user-service:test :oenexa-user-service:jacocoTestReport :oenexa-user-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-user-service:bootRun
```
