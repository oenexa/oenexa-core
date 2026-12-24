# `oenexa-kyc-service` — Developer Notes

Customer identity verification, tiered onboarding (Tier 1/2/3), enterprise KYB/KYC submissions, PEP/sanctions screening, Source of Funds/Source of Wealth tracking, configurable risk/trust scoring, explainable compliance decisions, and document upload storage.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8083}` |
| **Base Package** | `org.oenexa.kyc` |
| **Database** | MySQL (`${MYSQL_DB:kyc_db}` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: ${SPRING_JPA_HIBERNATE_DDL_AUTO:validate}` |
| **Cache / Bus** | Redis (`${REDIS_HOST}`), Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-kyc-service.md) • [Development Plan](../docs/module-plans/oenexa-kyc-service-plan.md) |

---

## Key Components

- **Controller:** `KycController` (`/api/v1/kyc`).
- **Engines & Services (`org.oenexa.kyc.service` & `impl`)**:
  - `KycService` / `KycServiceImpl`, `KycEvaluationCoordinator`, `KycTierOnboardingHelper`, `KycProfileHelper`, `KycMapper`.
  - `ComplianceDecisionEngine` — configurable policy version (`oenexa.kyc.compliance.policy-version`) and auto-approve trust threshold (`oenexa.kyc.compliance.min-auto-approve-trust`).
  - `KycRiskEngine` — configurable FATF high-risk (`oenexa.kyc.risk.high-risk-jurisdictions`) and grey-list (`oenexa.kyc.risk.grey-list-jurisdictions`) country sets.
  - `PepSanctionsScreeningService` — configurable beneficial ownership threshold (`oenexa.kyc.beneficial-ownership-threshold`).
  - `KycTrustEngine`, `SourceOfFundsWealthService`, `KycComplianceAuditEventService`.
  - `KycProviderService` (`InternalKycProviderServiceImpl`), `StorageService` (`S3StorageServiceImpl` configured via `oenexa.kyc.storage.base-url` / `KYC_STORAGE_BASE_URL`).
- **Entities & Migrations:** 16 domain entities/enums (`KycProfileEntity`, `DocumentEntity`, `KycDecisionEntity`, `KycRiskAssessmentEntity`, `KycTrustAssessmentEntity`, `PepScreeningEntity`, `SanctionsScreeningEntity`, `SourceOfFundsEntity`, `SourceOfWealthEntity`, `VerificationHistoryEntity`, etc.) and `V1__init_kyc_schema.sql` (`kyc_verifications`).
- **Kafka Producer:** `KycEventProducer` publishing to configurable topics `oenexa.kafka.topics.kyc-status-updated` and `oenexa.kafka.topics.kyc-events`.

---

## REST Endpoints (`/api/v1/kyc`)

- **Public:** `GET /tiers` (plus `SecurityConstants.PUBLIC_URLS`).
- **Authenticated:** `GET /status`, `GET /enterprise/status`, `GET /overview`, `POST /verify/tier1`, `POST /verify/tier2`, `POST /verify/tier3`, `POST /`, `POST /start`, `POST /submit`, `POST /submit-enterprise`, `POST /documents` (multipart).
- **Admin (`ROLE_ADMIN` in `KycSecurityConfig`):** `POST /approve`, `POST /reject`, `POST /review`, `POST /admin/review/{userId}`.

---

## Configuration & Environment Variables

All operational settings are externalized in `src/main/resources/application.yml` with zero hardcoded secrets:
- **Infra / Security:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_DB`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FLYWAY_ENABLED`, `SPRING_JPA_HIBERNATE_DDL_AUTO`, `KAFKA_BOOTSTRAP_SERVERS`, `REDIS_HOST`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.
- **KYC Domain & Topics:** `KYC_STORAGE_BASE_URL`, `KYC_BENEFICIAL_OWNERSHIP_THRESHOLD`, `KYC_HIGH_RISK_JURISDICTIONS`, `KYC_GREY_LIST_JURISDICTIONS`, `KYC_COMPLIANCE_POLICY_VERSION`, `KYC_MIN_AUTO_APPROVE_TRUST`, `KAFKA_TOPIC_KYC_STATUS_UPDATED`, `KAFKA_TOPIC_KYC_EVENTS`.
- **Note:** `flyway.enabled` defaults to `false`; enable `FLYWAY_ENABLED=true` when initializing a fresh MySQL schema with `ddl-auto: validate`.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-kyc-service:test :oenexa-kyc-service:jacocoTestReport :oenexa-kyc-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-kyc-service:bootRun
```
