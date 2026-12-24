# `oenexa-reporting-service` — Developer Notes

Generates tax reports (FIFO/LIFO/WAC accounting methods), profit & loss statements, and institutional audit exports with cryptographic integrity checksums.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8090}` |
| **Base Package** | `org.oenexa.reporting` |
| **Database** | MySQL (`reporting_db` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}` |
| **Search** | Elasticsearch (`${ELASTICSEARCH_URIS}`) |
| **Migrations** | `V1__init_reporting_schema.sql` (`generated_reports`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-reporting-service.md) • [Development Plan](../docs/module-plans/oenexa-reporting-service-plan.md) |

---

## Key Components

- **Controller:** `ReportController` (`/api/v1/reports`) — `POST /tax/generate`, `GET /tax/user/{userId}`, `POST /pnl/generate`, `GET /pnl/user/{userId}`, `POST /audit/export`, `GET /audit/{exportId}`.
- **Services:** `ReportService` / `ReportServiceImpl`, `ReportIntegrityChecksumService`.
- **Entities & Models:** `TaxReportEntity`, `ProfitLossReportEntity`, `InstitutionalAuditExportEntity`, `TaxAccountingMethod`, `ReportPeriod`, `ReportStatus`, `ExportFormat`, `ComplianceReport`, `FinancialReport`, `TaxReport`.

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FLYWAY_ENABLED`, `ELASTICSEARCH_URIS`, `JWT_SECRET`, `JWT_EXPIRATION_MS`, `JWT_REFRESH_EXPIRATION_MS`.
- **Security:** `POST /api/v1/reports/audit/export` and `GET /api/v1/reports/audit/**` require `ADMIN`, `AUDITOR`, or `COMPLIANCE` role; all other `/api/v1/reports/**` routes require authentication.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-reporting-service:test :oenexa-reporting-service:jacocoTestReport :oenexa-reporting-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-reporting-service:bootRun
```
