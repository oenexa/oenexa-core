# `oenexa-admin-service` — Developer Notes

Platform administration service for KYC reviews, user status/tier management, flagged transaction reviews, system controls, and staged rollout / mobile compatibility checks.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8093}` |
| **Base Package** | `org.oenexa.admin` |
| **Migrations** | `V1__init_admin_launch_schema.sql` (`launch_rollout_config`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-admin-service.md) • [Development Plan](../docs/module-plans/oenexa-admin-service-plan.md) |

---

## Key Components

- **Controllers (`org.oenexa.admin.controller`):**
  - `AdminKycController` (`/api/v1/admin/kyc`) — `POST /reviews`, `GET /{customerId}/history`.
  - `AdminLaunchController` (`/api/v1/admin/launch`) — `GET /status`, `PUT /stage`, `POST /beta-access`, `GET /mobile-compatibility`.
  - `AdminSystemController` (`/api/v1/admin/system`) — `GET /status`, `POST /controls`.
  - `AdminTransactionController` (`/api/v1/admin/transactions`) — `POST /{transactionId}/review`, `GET /{transactionId}`, `GET /flagged`.
  - `AdminUserController` (`/api/v1/admin/users`) — `POST /{userId}/sync`, `PATCH /{userId}/status`, `PATCH /{userId}/tier`, `GET /{userId}`, `GET /`.
- **Services:** `AdminKycService`, `AdminSystemService`, `AdminTransactionService`, `AdminUserService` (+ `impl/`), `LaunchRolloutService`.

---

## Configuration & Gotchas

- **Security:** `AdminSecurityConfig` protects all `/api/v1/admin/**` routes with `hasRole("ADMIN")` (only `SecurityConstants.PUBLIC_URLS` are permitted).
- **Env Vars:** `SERVER_PORT`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET` (`oenexa.gateway.trust-secret`).
- **Gateway Route Note:** `oenexa-api-gateway` routes specific admin sub-paths (`/api/v1/admin/assets/**`, `/api/v1/admin/ledger/**`, `/api/v1/admin/custody/**`) to their owning services before falling through to `/api/v1/admin/**` (`admin-service`).

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-admin-service:test :oenexa-admin-service:jacocoTestReport :oenexa-admin-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-admin-service:bootRun
```
