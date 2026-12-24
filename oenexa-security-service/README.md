# `oenexa-security-service` — Developer Notes

Cryptographic authorization, HMAC nonce/signature validation, ML-KEM-768 PQC vault envelope secret rotation, device fingerprinting, fraud detection, and threat analysis service.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8088}` |
| **Base Package** | `org.oenexa.securitysvc` |
| **Database** | MySQL (`security_db` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}` |
| **Search / Bus** | Elasticsearch (`${ELASTICSEARCH_URIS}`), Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`) |
| **Further Reading** | [Development Plan](../docs/module-plans/oenexa-security-service-plan.md) • [PQC Migration Plan](../docs/security/PQC_END_TO_END_MIGRATION_PLAN.md) |

---

## Key Components

- **Controller:** `SecurityController` (`/api/v1/security`) — `POST /vault/rotate`, `GET /vault/{keyName}/active`, `GET /vault/{keyName}/history`, `POST /hmac/validate`, `POST /authorize`, `POST /fraud/evaluate`, `POST /events`.
- **Services:** `SecurityVaultService` / `Impl`, `PqcVaultEnvelopeService`, `DeviceFingerprintService` / `Impl`, `FraudDetectionService` / `Impl`, `ThreatAnalysisService` / `Impl`.
- **Entities & Migrations:** `SecretKeyEntity`, `SecretStatus`, `HmacNonceEntity`, `FraudEventEntity`, `InvestigationEntity`, `RiskScoreEntity`, `SecurityEventEntity`, and `V1__init_security_schema.sql` (`secret_keys`).
- **Kafka Consumer:** `SecurityEventConsumer` listening on `${oenexa.kafka.topics.security-events:oenexa.security.events}` (group `${spring.kafka.consumer.group-id:oenexa-security-service-group}`).

---

## Configuration & Gotchas

- **Security:** `/api/v1/security/vault/**` requires `ROLE_ADMIN`; all other `/api/v1/security/**` endpoints require authentication (`SecurityConstants.PUBLIC_URLS` permitted).
- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `KAFKA_BOOTSTRAP_SERVERS`, `ELASTICSEARCH_URIS`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-security-service:test :oenexa-security-service:jacocoTestReport :oenexa-security-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-security-service:bootRun
```
