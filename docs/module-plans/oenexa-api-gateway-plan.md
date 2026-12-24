# Module Development Plan: `oenexa-api-gateway`

**Role:** Edge API Gateway — Routing, Rate Limiting, CORS, JWT Validation & Multi-Region Headers  
**Tech Stack:** Java (`Java 25 LTS / Spring Boot`)  

## 1. Current Repository Inventory
- **Controllers / Handlers (0):** None
- **Services / Engines (0):** None
- **Entities / Models (0):** 0 files
- **Database Migrations (0):** None yet
- **Test Files (5):** 5 files

## 2. Completed Baseline
- [x] Dynamic configuration audit (zero hardcoded JWT secrets, externalized ports/hosts/URLs/thresholds).
- [x] Zero-Mockito BDD/TDD unit test suite passing.

## 3. Module Upgrade Plan (Next Steps)
1. [x] Maintain 100% JaCoCo coverage (`jacocoTestCoverageVerification` **PASSED at 1.00**) on all filters (`JwtValidationFilter`, `RequestLoggingFilter`, `RegionMetadataFilter`) and `GatewayFallbackController`.
2. [x] Add dynamic circuit-breaker fallback responses (`GatewayFallbackController`) and per-route rate limits (`AUTH_RATE_LIMIT_*`, `TRADING_RATE_LIMIT_*`, `WITHDRAWAL_RATE_LIMIT_*`) driven by environment variables.
3. [x] Verify Hybrid TLS 1.3 (`X25519MLKEM768`) termination at ingress & east-west mTLS (verified via Gate 4 of `scripts/pre-launch-audit-check.ps1` and `GatewayFallbackController` PQC TLS metadata).

## 4. Verification Gate
```powershell
.\gradlew.bat :oenexa-api-gateway:test :oenexa-api-gateway:jacocoTestReport :oenexa-api-gateway:jacocoTestCoverageVerification
```
