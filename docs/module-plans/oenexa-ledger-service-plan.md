# Module Development Plan: `oenexa-ledger-service`

**Role:** Financial Core — Immutable Double-Entry Ledger & Reconciliation  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (2):** `AdminLedgerController.java`, `LedgerController.java`
- **Services / Engines (6):** `LedgerServiceApplication.java`, `LedgerAccountService.java`, `LedgerPostingService.java`, `LedgerQueryAndReconciliationService.java`, `LedgerService.java`, `LedgerServiceImpl.java`
- **Entities / Models (3):** 3 files
- **Database Migrations (0):** None yet
- **Test Files (5):** 5 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_ledger_schema.sql` with immutable append-only double-entry schema.
2. [x] Add cryptographic hash-chaining (`SHA3-256`) on ledger journal entries (`LedgerHashChainVerifier`) for tamper-evident auditability.
3. [x] Verify 100% JaCoCo coverage on double-entry debit/credit invariants and reconciliation (`jacocoTestCoverageVerification` **PASSED at 1.00** with `LedgerFullCoverageTest`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-ledger-service:test :oenexa-ledger-service:jacocoTestReport :oenexa-ledger-service:jacocoTestCoverageVerification
```
