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
| **Phase 2 — Financial** | Wallet, Payment, Banking | Step 12: `oenexa-wallet-service` (7 wallet types, `100%` JaCoCo); Payment/Banking baseline `100%` | Live deposits/withdrawals, P2P transfers, fee engine |
| **Phase 3 — Trading** | Spot, Margin, Matching, Market Data | Trading Go baseline (`93%` API, `95%` Kafka); Matching (`100%`); Market Data baseline (`100%`) | Margin, futures, `<1ms` load verification |
| **Phase 4 — Intelligence** | Security, Risk, AI Bots | Security & Risk baselines (`100%` coverage) | AI trading assistant, copy trading |
| **Phase 5 — Enterprise** | Admin, Reporting, Analytics | Admin, Reporting, Analytics baselines (`100%` coverage) | Multi-region rollout, `1M`-user load tests |
| **Phase 6 — Launch** | Rollout & Mobile | — | Private/public beta, 3rd-party audit, launch, iOS/Android |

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
