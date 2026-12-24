# Module Development Plan: `oenexa-identity-service`

**Role:** Core Service — Authentication, MFA/TOTP, Passkeys, Sessions & OIDC/JWKS  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (6):** `AddressController.java`, `AuthController.java`, `BiometricController.java`, `DocumentController.java`, `IdentityController.java`, `JwksController.java`
- **Services / Engines (19):** `IdentityServiceApplication.java`, `AddressService.java`, `AuthService.java`, `BiometricVerificationService.java`, `CustomUserDetailsService.java`, `IdentityDocumentService.java`, `IdentityManagementService.java`, `NotificationService.java`, `PersonalProfileService.java`, `AddressServiceImpl.java`, `AuthServiceImpl.java`, `BiometricVerificationServiceImpl.java`
- **Entities / Models (52):** 52 files
- **Database Migrations (0):** None yet
- **Test Files (14):** 14 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Add Flyway SQL migration `V1__init_identity_schema.sql` for deterministic production schema evolution.
2. [x] Extend `JwksController` to publish versioned PQC capability metadata (`ML-DSA-65`, `ML-KEM-768`, `X25519MLKEM768`) on `/.well-known/openid-configuration`.
3. [x] Maintain `100%` JaCoCo coverage (verified via `:oenexa-identity-service:jacocoTestCoverageVerification`).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-identity-service:test :oenexa-identity-service:jacocoTestReport :oenexa-identity-service:jacocoTestCoverageVerification
```
