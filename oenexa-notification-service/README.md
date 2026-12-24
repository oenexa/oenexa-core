# `oenexa-notification-service` — Developer Notes

Multi-channel transactional notification delivery service (Email, SMS, Push) with templating, exponential retry backoff, provider failover, and Dead Letter Queue (DLQ) inspection/reprocessing.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8089}` |
| **Base Package** | `org.oenexa.notification` |
| **Database** | MySQL (`notification_db` via `${MYSQL_HOST}:${MYSQL_PORT}`) |
| **Mail / Bus** | SMTP (`${MAIL_HOST}:${MAIL_PORT}`), Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`) |
| **Migrations** | `V1__init_notification_schema.sql` (`notification_deliveries`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-notification-service.md) • [Development Plan](../docs/module-plans/oenexa-notification-service-plan.md) |

---

## Key Components

- **Controller:** `NotificationController` (`/api/v1/notifications`) — `POST /send`, `POST /render`, `GET /dlq`, `POST /dlq/{dlqId}/reprocess`, `GET /{id}`, `GET /user/{userId}`.
- **Services & Providers:** `NotificationService` / `Impl`, `EmailService` / `Impl` (`PrimaryEmailProvider`, `FallbackEmailProvider`), `SmsService` / `Impl` (`PrimarySmsProvider`, `FallbackSmsProvider`), `PushNotificationService` / `Impl`, `NotificationRetryPolicyService` (`oenexa.notification.retry.dlq-topic`), `TemplateEngine` / `NotificationTemplate`.
- **Entities:** `NotificationEntity`, `EmailLogEntity`, `SmsLogEntity`, `DlqRecordEntity`, `NotificationChannel`, `NotificationStatus`.
- **Kafka Consumer:** `NotificationEventConsumer` listening on `${oenexa.kafka.topics.notifications:oenexa.notifications.inbound}` (group `${spring.kafka.consumer.group-id:oenexa-notification-service-group}`).

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `KAFKA_BOOTSTRAP_SERVERS`, `MAIL_HOST`, `MAIL_PORT`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`, `oenexa.notification.retry.dlq-topic`.
- **Security:** `/api/v1/notifications/dlq/**` requires `ROLE_ADMIN`; all other notification routes require authentication (`SecurityConstants.PUBLIC_URLS` permitted).

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-notification-service:test :oenexa-notification-service:jacocoTestReport :oenexa-notification-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-notification-service:bootRun
```
