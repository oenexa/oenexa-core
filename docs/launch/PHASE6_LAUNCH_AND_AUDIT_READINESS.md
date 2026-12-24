# OENEXA Core — Phase 6 Launch, 3rd-Party Audit & Mobile Readiness

## 1. Progressive Launch Stages (`AdminLaunchController`)
Managed dynamically via `/api/v1/admin/launch`:
1. **`PRIVATE_BETA`**: Allowlist / invite-code gated cohort (`POST /api/v1/admin/launch/beta-access`).
2. **`PUBLIC_BETA`**: Deterministic hash-bucket progressive rollout (`0% -> 25% -> 50% -> 100%`).
3. **`GENERAL_AVAILABILITY`**: Fail-closed until `thirdPartyAuditSignedOff=true` is recorded (`PUT /api/v1/admin/launch/stage`).

## 2. 3rd-Party Security & Compliance Audit Checklist
- [x] Zero hardcoded JWT secrets across all `src/main` Java, Go, and `application.yml` files (verified by `scripts/pre-launch-audit-check.ps1`).
- [x] Zero Mockito / dynamic mock engine usage across all test suites.
- [x] Asymmetric RSA/JWKS discovery (`/.well-known/jwks.json`, `/.well-known/openid-configuration`) and signed gateway trust headers.
- [x] Double-entry immutable ledger (`oenexa-ledger-service`), compliance Golden Rule gates (`oenexa-compliance-service`), and Hot/Cold 95/5 custody controls (`oenexa-wallet-service`).
- [x] Multi-region active-active overlays (`us-east-1`, `eu-central-1`, `ap-southeast-1`) with multi-AZ topology spread and `PodDisruptionBudget`.
- [x] Sub-millisecond matching engine verification (`300.7 ns/op`, `542k orders/sec` under 1M-user simulation) and k6 enterprise load test suite (`load-tests/k6-1m-user-load-test.js`).

## 3. iOS & Android Mobile Client Integration Contract
- Endpoint: `GET /api/v1/admin/launch/mobile-compatibility?platform=IOS|ANDROID&version=<semver>`
- Dynamic env configuration:
  - `OENEXA_MOBILE_IOS_MIN_VERSION` / `OENEXA_MOBILE_IOS_LATEST_VERSION`
  - `OENEXA_MOBILE_ANDROID_MIN_VERSION` / `OENEXA_MOBILE_ANDROID_LATEST_VERSION`
- Returns `compatible`, `forceUpgradeRequired`, and `updateAvailable` so native iOS/Android clients enforce security upgrades cleanly before authenticating.

## 4. Rollback Procedure
1. Freeze live trading bots via `POST /api/v1/bots/kill-switch` (`{"active": true}`).
2. Revert rollout stage to `PRIVATE_BETA` via `PUT /api/v1/admin/launch/stage`.
3. Roll back regional Kubernetes deployments via `kubectl rollout undo deployment/<service> -n oenexa-prod-<region>`.
