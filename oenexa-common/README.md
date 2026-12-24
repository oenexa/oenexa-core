# `oenexa-common` — Developer Notes

Shared `java-library` module providing platform-wide domain enums, JPA base entities, standardized API DTOs, Kafka event envelopes/topic constants, exception contracts, and cryptographic/validation utilities used across every Java service in `oenexa-core`.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Shared Java Library (`java-library`, non-executable) |
| **Java / Build** | Java 25 LTS / Gradle (`:oenexa-common`) |
| **Base Package** | `org.oenexa.common` |
| **Runtime Port** | N/A |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-common.md) • [Development Plan](../docs/module-plans/oenexa-common-plan.md) |

---

## Key Packages & Components

- **Base Entities (`org.oenexa.common.entity`)**:
  - `BaseEntity`, `AuditableEntity` — shared JPA superclasses for ID/timestamp/audit metadata.
- **Standard API & Compliance DTOs (`org.oenexa.common.dto`)**:
  - `ApiResponse<T>`, `ErrorResponse`, `PageResponse<T>`, `ValidationError`, `ComplianceEvaluationResult`.
- **Exceptions (`org.oenexa.common.exception`)**:
  - `GlobalExceptionHandler` (`@RestControllerAdvice` baseline), `BusinessException`, `ComplianceViolationException`, `DuplicateResourceException`, `InsufficientBalanceException`, `ResourceNotFoundException`, `UnauthorizedException`.
- **Kafka Contracts (`org.oenexa.common.event`)**:
  - `EventTopics` — central registry of all platform Kafka topic names (including `dlqTopic(topic)` helper) across identity, KYC/KYB, compliance, wallet, custody, ledger, deposits, withdrawals, exchange, market data, liquidity, OMS, settlement, portfolio, payments, audit, and notifications.
  - `BaseEvent`, `DomainEvent`, `PlatformEvent`, `OenexaEventEnvelope`.
- **Domain Constants (`org.oenexa.common.constant`)**:
  - Shared enums including `AccountStatus`, `AccountTier`, `KycLevel`, `KycStatus`, `KycVerificationLevel`, `ComplianceDecision`, `ComplianceCaseStatus`, `RiskLevel`, `TrustTier`, `WalletType`, `TransactionType`, `TransactionStatus`, `TransferType`, `OrderSide`, `OrderType`, `OrderStatus`, `MarketType`, `NotificationChannel`, `AmlPatternType`, `FraudType`, `PepCategory`, `SanctionsMatchType`, `BlockchainRiskCategory`, `IdentityStatus`, `IdentityType`, `SourceOfFundsType`, `SourceOfWealthType`, and `AppConstants`.
- **Utilities (`org.oenexa.common.util`)**:
  - `AesEncryptionUtils`, `AuditSignatureUtils`, `CryptoUtils`, `DateUtils`, `TotpUtils`, `ValidationUtils`.
- **Coin Catalog (`org.oenexa.common.catalog`)**:
  - `CoinCatalog` — dynamically loads the unified coin list and per-coin market stats, USD prices, pair fallback prices, minimum deposits, withdrawal/network fee schedules, network confirmations, and EVM contract mappings from `classpath:/coins-catalog.json` (or an external JSON file via `OENEXA_COINS_CATALOG_PATH`).

---

## Dependencies

Exports (`api`) `spring-boot-starter-web`, `spring-boot-starter-validation`, `spring-boot-starter-data-jpa`, `commons-lang3`, `guava`, `spring-kafka`, `jackson-databind`, and `jackson-datatype-jsr310`.

---

## Developer Guidelines & Gotchas

- **Zero-Mockito & 100% Coverage:** Root `build.gradle.kts` excludes `org.mockito` across all subprojects and enforces `1.00` JaCoCo instruction/branch coverage (excluding `dto`, `entity`, `model`, `constant`, `event`, `config`, `kafka`).
- **Contract Changes:** Modifying `EventTopics`, `ApiResponse`, or `PlatformEvent` impacts all downstream services—coordinate schema/serialization compatibility before changing field names.

---

## Build & Test

```powershell
# Windows
.\gradlew.bat :oenexa-common:test :oenexa-common:jacocoTestReport :oenexa-common:jacocoTestCoverageVerification

# Linux / macOS
./gradlew :oenexa-common:test :oenexa-common:jacocoTestReport :oenexa-common:jacocoTestCoverageVerification
```
