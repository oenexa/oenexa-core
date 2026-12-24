# `oenexa-identity-service` — Developer Notes

Authentication, OIDC/JWKS discovery, MFA, session management, identity/document/biometric verification, and address management service.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `8081` (`SERVER_PORT`) |
| **Base Package** | `org.oenexa.identity` |
| **Database** | MySQL (`identity_db`, default `localhost:3307`), Flyway `enabled: true`, `ddl-auto: validate` |
| **Cache / Bus** | Redis (`REDIS_HOST`), Apache Kafka (`KAFKA_BOOTSTRAP_SERVERS`) |
| **Docker Compose** | `Dockerfile.identity` (`docker-compose.prod.yml` service `identity-service`) |
| **Further Reading** | [Development Plan](../docs/module-plans/oenexa-identity-service-plan.md) |

---

## Key Packages & Components

- **Controllers (`org.oenexa.identity.controller`)**:
  - `AuthController` (`/api/v1/auth`) — registration, login, email/phone verification, MFA enable/verify, refresh, logout.
  - `JwksController` — `/.well-known/jwks.json`, `/.well-known/openid-configuration`.
  - `IdentityController` (`/api/v1`) — identity CRUD, `/customers/{id}`, `/identities/profiles`.
  - `DocumentController` (`/api/v1/documents`), `BiometricController` (`/api/v1/biometrics`), `AddressController` (`/api/v1/addresses`).
- **Services (`org.oenexa.identity.service` & `impl`)**:
  - `AuthService` / `AuthServiceImpl`, `IdentityMfaAndSessionService`, `CustomUserDetailsService`.
  - `IdentityManagementService`, `PersonalProfileService`, `IdentityDocumentService`, `BiometricVerificationService`, `AddressService`.
  - `NotificationService` (`ConsoleNotificationServiceImpl`, `SendGridEmailService`, `TwilioSmsService`).
- **Entities & Migrations**:
  - `UserEntity`, `RoleEntity`, `PermissionEntity`, `UserRoleEntity`, `UserSessionEntity`, `DeviceEntity`, `LoginAuditEntity`, `IdentityEntity`, `IdentityGraphEntity`, `PersonalProfileEntity`, `IdentityDocumentEntity`, `BiometricVerificationEntity`, `AddressEntity`.
  - Flyway migration: `src/main/resources/db/migration/V1__init_identity_schema.sql`.
- **Kafka Producers (`org.oenexa.identity.kafka.producer`)**:
  - `IdentityEventProducer`, `IdentityEventPublisher`, `IdentityEventPublisherImpl`.

---

## REST Endpoints

- **Public (`permitAll` in `SecurityConfig`):**
  - `POST /api/v1/auth/register`, `POST /api/v1/auth/login`, `POST /api/v1/auth/verify-email`, `POST /api/v1/auth/verify-phone`, `POST /api/v1/auth/mfa/enable`, `POST /api/v1/auth/mfa/verify`, `POST /api/v1/auth/refresh`, `POST /api/v1/auth/logout`
  - `GET /.well-known/jwks.json`, `GET /.well-known/openid-configuration`
  - `GET /actuator/health/**`
- **Authenticated (`anyRequest().authenticated()`):**
  - `POST|GET|PUT|DELETE /api/v1/identities/**`, `GET /api/v1/customers/{id}`, `POST /api/v1/identities/profiles`
  - `POST /api/v1/documents`, `POST /api/v1/documents/verify`, `GET /api/v1/documents/customer/{customerId}`
  - `POST /api/v1/biometrics/verify`, `GET /api/v1/biometrics/customer/{customerId}`
  - `POST /api/v1/addresses`, `GET /api/v1/addresses/customer/{customerId}`

---

## Kafka Events

- Publishes to:
  - `${oenexa.kafka.topics.user-registered:user.registered}`, `${oenexa.kafka.topics.user-login:user.login}` (via `IdentityEventProducer`)
  - `EventTopics.TOPIC_IDENTITY_EVENTS` (`identity-events`) for `IDENTITY_*` and `BIOMETRIC_*`/`FACE_MATCH_*` events
  - `EventTopics.TOPIC_DOCUMENT_EVENTS` (`document-events`) for `DOCUMENT_UPLOADED`/`DOCUMENT_VERIFIED`/`DOCUMENT_REJECTED`

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `SPRING_JPA_HIBERNATE_DDL_AUTO`, `KAFKA_BOOTSTRAP_SERVERS`, `REDIS_HOST`, `oenexa.identity.fallback-ip` (`UNKNOWN` by default when request IP is absent), `oenexa.identity.max-failed-login-attempts`, `oenexa.identity.lockout-minutes`, `oenexa.identity.otp-expiry-minutes`.
- **JWT Keys:** `JWT_ISSUER`, `JWT_AUDIENCE`, `JWT_KEY_ID`, `JWT_ASYMMETRIC_ENABLED`, `JWT_ALLOW_LEGACY_HS256` (`false` in `docker-compose.prod.yml`), `JWT_PRIVATE_KEY_PEM`, `JWT_PUBLIC_KEY_PEM`.
- **Flyway:** Enabled by default (`flyway.enabled: true`) unlike several downstream services.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-identity-service:test :oenexa-identity-service:jacocoTestReport :oenexa-identity-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-identity-service:bootRun
```
