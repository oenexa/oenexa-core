# OENEXA Core — Delivery Roadmap & Local Setup

> Part of the [OENEXA Core Development Process Guides](./README.md). Completed items must not be re-executed unless modified or explicitly requested.

## 1. Delivery Phases (Phases 1–6)

### Phase 1: Foundation (`100% COMPLETE`)
1. Root Gradle project (`19` modules, Java 25 toolchain) & shared libs (`oenexa-common`, `oenexa-security-common`) — `100%` JaCoCo
2. Docker infra (`10` DBs via `scripts/init-databases.sql`) & CI (`backend-ci.yml`)
3. `oenexa-api-gateway`, `oenexa-identity-service` (`1116/1116` instructions, OTP, MFA, lockout, Kafka events), `oenexa-user-service`, `oenexa-kyc-service`, `oenexa-notification-service`, `oenexa-audit-service` — all `100%` verified.

### Phases 2–6 Roadmap Status
| Phase | Focus | Completed | Remaining / Planned |
| :--- | :--- | :--- | :--- |
| **Phase 2 — Financial** | Wallet, Payment, Banking | **COMPLETE**: `oenexa-wallet-service` (7 wallet types, P2P transfers, Hot/Cold custody), live deposits/withdrawals (`oenexa-withdrawal-service`, `oenexa-blockchain-monitoring-service`), dynamic fee engine (`oenexa-payment-service`, `oenexa-banking-service`) | — |
| **Phase 3 — Trading** | Spot, Margin, Matching, Market Data | **COMPLETE**: Spot, Margin (`/api/v1/margin/**`), and Perpetual/Quarterly Futures (`/api/v1/futures/**`) in `oenexa-trading-service`; Matching Engine `<1ms` load verification (`300.7 ns/op`, 10k orders avg `189ns`); OMS & Market Data dynamic feeds | — |
| **Phase 4 — Intelligence** | Security, Risk, AI Bots | **COMPLETE**: Security & Risk baselines (`100%` coverage); Bitget Spot Grid Bot (`/api/v1/bots/**`), Copy Trading Engine (`/api/v1/copy-trading/**`), and AI Trading Assistant (`/api/v1/ai-assistant/**`) | — |
| **Phase 5 — Enterprise** | Admin, Reporting, Analytics | **COMPLETE**: Admin, Reporting, Analytics baselines; Multi-region K8s overlays (`us-east-1`, `eu-central-1`, `ap-southeast-1`) with multi-AZ topology spread, PDBs, & `RegionMetadataFilter`; `1M`-user k6 load suite (`load-tests/`) & Go concurrent scale verification (`542k orders/sec`, `avg=50.3µs`) | — |
| **Phase 6 — Launch** | Rollout & Mobile | **COMPLETE**: Private/Public Beta & GA rollout controller (`/api/v1/admin/launch/**`), fail-closed 3rd-party audit sign-off gate, iOS/Android semver compatibility API, launch runbook (`docs/launch/PHASE6_LAUNCH_AND_AUDIT_READINESS.md`), & automated pre-launch security audit script (`scripts/pre-launch-audit-check.ps1`) | — |

## 2. Local Environment & IntelliJ Setup

```bash
git clone https://github.com/oenexa/oenexa-core.git
cd oenexa-core
docker compose up -d && docker compose ps
./gradlew build -x test
./gradlew :oenexa-identity-service:bootRun   # Run one service
./gradlew test                               # Execute all test suites
```

- **IntelliJ IDEA:** Open `build.gradle.kts` as Gradle project, set Java 25 SDK, enable Lombok/MapStruct annotation processing, install Lombok plugin, import `.editorconfig`.
