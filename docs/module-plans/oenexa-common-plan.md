# Module Development Plan: `oenexa-common`

**Role:** Shared Library — Common DTOs, Exceptions, Events, Crypto & Validation Utils  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (0):** None
- **Services / Engines (0):** None
- **Entities / Models (4):** 4 files
- **Database Migrations (0):** None yet
- **Test Files (9):** 9 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add PQC-safe `SHA3-256` (`sha3_256`) & `HKDF-SHA3-256` (`hkdfSha3_256`) helper utilities in `CryptoUtils` alongside existing `AES-256-GCM` helpers (`100%` line coverage on all new methods).
2. [x] Verify 100% JaCoCo instruction coverage across all shared utility, exception, and event classes (`jacocoTestCoverageVerification` **PASSED at 1.00**).
3. [x] Ensure zero hardcoded magic values or deprecated Java/Spring APIs (verified with `CommonFullCoverageTest` and `pre-launch-audit-check.ps1`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-common:test :oenexa-common:jacocoTestReport :oenexa-common:jacocoTestCoverageVerification
```
