# Module Development Plan: `oenexa-security-service`

**Role:** Security Platform — Cryptographic Vault, HMAC Auth, Fraud Detection & Threat Analysis  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (1):** `SecurityController.java`
- **Services / Engines (9):** `SecurityServiceApplication.java`, `DeviceFingerprintService.java`, `FraudDetectionService.java`, `SecurityVaultService.java`, `ThreatAnalysisService.java`, `DeviceFingerprintServiceImpl.java`, `FraudDetectionServiceImpl.java`, `SecurityVaultServiceImpl.java`, `ThreatAnalysisServiceImpl.java`
- **Entities / Models (7):** 7 files
- **Database Migrations (0):** None yet
- **Test Files (9):** 9 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Upgrade Vault DEK wrapping using `MlKem768EnvelopeCipher` (FIPS 203) alongside `AES-256-GCM` (`PqcVaultEnvelopeService`) and create NIST IR 8547 `CRYPTO_INVENTORY.md` (Phase PQC-3).
2. [x] Add Flyway SQL migration `V1__init_security_schema.sql` for secret key versions, nonces, and investigations.
3. [ ] Drive `FraudDetectionServiceImpl`, `ThreatAnalysisServiceImpl`, and `SecurityVaultServiceImpl` to 100% JaCoCo coverage.

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-security-service:test :oenexa-security-service:jacocoTestReport :oenexa-security-service:jacocoTestCoverageVerification
```
