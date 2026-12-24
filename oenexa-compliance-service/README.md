# `oenexa-compliance-service` — Developer Notes

Enterprise compliance platform enforcing the Golden Rule gatekeeper, AML pattern detection & FinCEN SAR XML generation, blockchain/VASP Travel Rule screening, corporate KYB & UBO traversal, device intelligence (impossible travel), fraud detection, trust scoring, and compliance case management.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8092}` |
| **Base Package** | `org.oenexa.compliance` |
| **Database** | MySQL (`${MYSQL_DB:compliance_db}` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: ${SPRING_JPA_HIBERNATE_DDL_AUTO:validate}` |
| **Event Bus** | Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `compliance-service-group`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-compliance-service.md) • [Development Plan](../docs/module-plans/oenexa-compliance-service-plan.md) |

---

## Key Components

- **Controllers (`org.oenexa.compliance.controller`):**
  - `ComplianceGatekeeperController` (`/api/v1/compliance/gatekeeper`) — `POST /evaluate`, `POST /assess`, `GET /history/{customerId}`.
  - `AmlController` (`/api/v1/compliance/aml`) — evaluation, transaction ingest, alerts, disposition, SAR filing & XML export (`GET /sars/{sarId}/export`), rules.
  - `BlockchainComplianceController` (`/api/v1/compliance/blockchain`) — wallet/tx screening, Travel Rule initiate/verify, VASP directory.
  - `ComplianceCaseController` (`/api/v1/compliance/cases`) — case lifecycle, actions, evidence, notes, timeline, SAR links.
  - `CorporateKybController` (`/api/v1/compliance/kyb`) — verify/onboard, ownership tree, officers, shareholders, documents, decision evaluation.
  - `DeviceIntelligenceController` (`/api/v1/compliance/device`) — telemetry, risk evaluation, impossible travel check.
  - `FraudController` (`/api/v1/compliance/fraud`) — screening, transaction & account-takeover evaluation.
  - `TrustEngineController` (`/api/v1/compliance/trust`) — trust scoring.
- **Engines & Helpers:** `AmlPatternDetectionEngine`, `BlockchainRiskEngine`, `CaseStateMachineEngine`, `CorporateRiskEngine`, `DeviceRiskEngine`, `FinCenSarGenerator`, `FraudEvaluationEngine`, `HaversineGeoEngine`, `TravelRuleEngine`, `UboTraversalEngine`, `ComplianceAuditSigner`.
- **Migrations:** `V1__init_compliance_schema.sql` (`compliance_decisions`).

---

## Kafka Integrations

- **Publishes:** `EventTopics.TOPIC_GATEKEEPER_EVENTS`, `GATEKEEPER_*`, `AML_ALERT_CREATED`, `SAR_FILED`, `BLOCKCHAIN_*`, `TRAVEL_RULE_*`, `COMPLIANCE_CASE_*`, `DEVICE_*`, `FRAUD_*`, `KYB_*`, `UBO_IDENTIFIED`, `TOPIC_TRUST_EVENTS`, `TRUST_EVALUATED`.
- **Consumes:** `ComplianceEventConsumer` on `EventTopics.CUSTOMER_CREATED` (group `${oenexa.kafka.compliance.customer-group:compliance-customer-group}`).

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_DB`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FLYWAY_ENABLED`, `SPRING_JPA_HIBERNATE_DDL_AUTO`, `KAFKA_BOOTSTRAP_SERVERS`, `OENEXA_AUDIT_HMAC_SECRET`, `OENEXA_GATEWAY_TRUST_SECRET`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, plus `oenexa.compliance.vasp.*` URL overrides.
- **Security:** `/api/v1/compliance/cases/**` and `/api/v1/compliance/aml/**` allow `ROLE_ADMIN`, `ROLE_COMPLIANCE_OFFICER`, `ROLE_USER`; all other compliance routes require authentication.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-compliance-service:test :oenexa-compliance-service:jacocoTestReport :oenexa-compliance-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-compliance-service:bootRun
```
