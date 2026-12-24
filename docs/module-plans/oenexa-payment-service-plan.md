# Module Development Plan: `oenexa-payment-service`

**Role:** Financial Core — Fiat/Card Payment Orchestration, Idempotency & Fee Engine  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `PaymentController.java`
- **Services / Engines (3):** `PaymentServiceApplication.java`, `PaymentService.java`, `PaymentServiceImpl.java`
- **Entities / Models (2):** 2 files
- **Database Migrations (0):** None yet
- **Test Files (3):** 3 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_payment_schema.sql` with unique idempotency key constraints.
2. [x] Externalize multi-method fee schedules (`CARD`, `SEPA`, `WIRE`, `CRYPTO`) into dynamic runtime config (`PaymentServiceImpl.updateFeeRate` / `resolveFeeRate`).
3. [x] Drive `PaymentServiceImpl` to 100% JaCoCo coverage (`jacocoTestCoverageVerification` **PASSED at 1.00** with `PaymentServiceEdgeCoverageTest`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-payment-service:test :oenexa-payment-service:jacocoTestReport :oenexa-payment-service:jacocoTestCoverageVerification
```
