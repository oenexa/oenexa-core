# `oenexa-audit-service` — Developer Notes

Immutable append-only audit and user activity log service with cryptographic event integrity verification, MySQL persistence, Elasticsearch indexing support, and Kafka event ingestion.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8091}` |
| **Base Package** | `org.oenexa.audit` |
| **Database** | MySQL (`audit_db` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}` |
| **Search / Bus** | Elasticsearch (`${ELASTICSEARCH_URIS}`), Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`) |
| **Migrations** | `V1__init_audit_schema.sql` (`audit_logs`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-audit-service.md) • [Development Plan](../docs/module-plans/oenexa-audit-service-plan.md) |

---

## Key Components

- **Controller:** `AuditController` (`/api/v1/audit`) — `POST /logs`, `POST /activity`, `GET /correlation/{correlationId}`, `GET /user/{userId}`, `GET /severity/{severity}`, `GET /event-type/{eventType}`, `GET /{id}`, `GET /activity/user/{userId}`, `GET /activity/correlation/{correlationId}`.
- **Services:** `AuditService` / `AuditServiceImpl`, `AuditEventIntegrityService`.
- **Entities:** `AuditLogEntity`, `ActivityLogEntity`, `AuditEventType`, `AuditSeverity`, `AuditStatus`.
- **Kafka Consumer:** `AuditEventConsumer` listening on `${oenexa.kafka.topics.audit:oenexa.audit.events}` and `${oenexa.kafka.topics.activity:oenexa.activity.events}` (group `${spring.kafka.consumer.group-id:oenexa-audit-service-group}`).

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FLYWAY_ENABLED`, `KAFKA_BOOTSTRAP_SERVERS`, `ELASTICSEARCH_URIS`, `JWT_SECRET`, `JWT_EXPIRATION_MS`, `JWT_REFRESH_EXPIRATION_MS`.
- **Security:** `POST /api/v1/audit/logs` and `/activity` require authentication; `GET /api/v1/audit/**` requires `ADMIN`, `COMPLIANCE`, or `AUDITOR` role.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-audit-service:test :oenexa-audit-service:jacocoTestReport :oenexa-audit-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-audit-service:bootRun
```
