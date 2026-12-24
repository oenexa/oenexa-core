# Module Development Plan: `oenexa-security-common`

**Role:** Shared Library — JWT, Gateway Trust, RBAC & Post-Quantum Wallet Verification  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (0):** None
- **Services / Engines (1):** `PqcWalletBindingChallengeService.java`
- **Entities / Models (2):** 2 files
- **Database Migrations (0):** None yet
- **Test Files (10):** 10 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Implement Java 25 native `ML-KEM-768` (FIPS 203) hybrid envelope encryption helper (`MlKem768EnvelopeCipher`) for KMS/Vault key wrapping (Phase PQC-3).
2. [ ] Close remaining uncovered catch/edge lines in `OenexaStatelessAuthFilter`, `MlKem768EnvelopeCipher`, and `GatewayTrustVerifier` to pass 100% JaCoCo gate (`JwtTokenProvider`, `NodeRpcPqcSignatureVerifier`, and `PqcWalletBindingChallengeService` are now at 100%).
3. [x] Prepare dual-key JWKS metadata support (`DualKeyJwksRegistry` supporting `RS256` + versioned FIPS 204 `ML-DSA-65` signing key descriptors, grace rotation, and fail-closed revocation/expiry).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-security-common:test :oenexa-security-common:jacocoTestReport :oenexa-security-common:jacocoTestCoverageVerification
```
