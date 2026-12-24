# `oenexa-banking-service` — Developer Notes

Direct banking integration, IBAN validation, beneficiary management with compliance gate checks, SEPA/ACH/wire transfers, and double-entry banking ledger entries.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8096}` |
| **Base Package** | `org.oenexa.banking` |
| **Database** | MySQL (`banking_db` via `${MYSQL_HOST}:${MYSQL_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: ${SPRING_JPA_HIBERNATE_DDL_AUTO:validate}` |
| **Cache / Bus** | Redis (`${REDIS_HOST}:${REDIS_PORT}`), Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `banking-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-banking-service.md) • [Development Plan](../docs/module-plans/oenexa-banking-service-plan.md) |

---

## Key Components

- **Controller:** `BankingController` (`/api/v1/banking`) — `POST /transfers`, `GET /iban/validate`, `GET /deposit-instructions`, `POST /deposits/confirm`, `POST /withdrawals`, `POST /beneficiaries`, `GET /beneficiaries`.
- **Services:** `BankingService` / `BankingServiceImpl`, `BeneficiaryComplianceGateService`, `BankingValidationAndRailHelper`.
- **Entities & Migrations:** `BankAccountEntity`, `BeneficiaryEntity`, `TransferEntity`, `LedgerEntryEntity`, `BankingRail`, repositories (`BankLedgerRepository`, `BeneficiaryRepository`, `TransferRepository`), and `V1__init_banking_schema.sql` (`bank_accounts`).
- **Security:** `BankingSecurityConfig` (`OenexaStatelessAuthFilter`; `SecurityConstants.PUBLIC_URLS` permitted, all other endpoints authenticated).

---

## Configuration & Gotchas

- **Gateway Route Note:** `oenexa-api-gateway` currently defines route predicate `/api/v1/bank-accounts/**,/api/v1/beneficiaries/**` for `banking-service`, whereas `BankingController` is mapped at `/api/v1/banking`. Verify gateway path alignment when routing externally.
- **Env Vars:** `SERVER_PORT`, `MYSQL_HOST`, `MYSQL_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `FLYWAY_ENABLED`, `SPRING_JPA_HIBERNATE_DDL_AUTO`, `KAFKA_BOOTSTRAP_SERVERS`, `REDIS_HOST`, `REDIS_PORT`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-banking-service:test :oenexa-banking-service:jacocoTestReport :oenexa-banking-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-banking-service:bootRun
```
