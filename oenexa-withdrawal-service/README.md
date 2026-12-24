# `oenexa-withdrawal-service` — Developer Notes

Multi-stage gated withdrawal workflow supporting whitelisted destination addresses, admin review/approval, EVM/BTC multi-chain custody signing & RPC broadcasting, and fail-closed live broadcast controls.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8105}` |
| **Base Package** | `org.oenexa.withdrawal` |
| **Database** | MySQL (`${DB_NAME:oenexa_withdrawal_db}` via `${DB_HOST}:${DB_PORT}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: validate` |
| **Event Bus** | Apache Kafka (`${KAFKA_BOOTSTRAP_SERVERS}`, group `withdrawal-service-group`) |
| **Docker Compose** | `Dockerfile.withdrawal` (`docker-compose.prod.yml` service `withdrawal-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-withdrawal-service.md) • [Development Plan](../docs/module-plans/oenexa-withdrawal-service-plan.md) |

---

## Key Components

- **Controller:** `WithdrawalController` (`/api/v1/withdrawals`) — `POST /request`, `GET /{withdrawalId}`, `GET /user/{userId}`, `GET /pending`, `POST /{withdrawalId}/review`, `POST /whitelist`, `GET /whitelist/user/{userId}`, `DELETE /whitelist/{whitelistId}`.
- **Services:** `WithdrawalService` / `WithdrawalServiceImpl`, `CustodyWithdrawalExecutionService`, `EvmRpcNonceAndFeeClient`, `MultiChainRpcBroadcaster`.
- **Entities & Migrations:** `WithdrawalEntity`, `WithdrawalWhitelistEntity`, `WithdrawalStatus`, and `V1__init_withdrawal_schema.sql` (`withdrawals`).
- **Kafka Producer:** `KafkaWithdrawalEventPublisher` -> `EventTopics.TOPIC_WITHDRAWAL_EVENTS` (`withdrawal-events`: `WITHDRAWAL_REQUESTED`, `WITHDRAWAL_APPROVED`, `WITHDRAWAL_BROADCASTED`, `WITHDRAWAL_CONFIRMED`, `WITHDRAWAL_REJECTED`).

---

## Configuration & Gotchas

### Native ONXC settlement hold

The withdrawal service rejects new ONXC requests and approval of existing native requests with HTTP 400. Direct custody execution also rejects native networks before key derivation in both live and dry-run modes. This prevents a simulated withdrawal from being recorded as completed. Existing requests remain available for review and rejection.

`NativeWithdrawalPolicy` reserves the asset `ONXC` and the network aliases `OENEXA`, `ONXC`, `OENEXA_PQC` and `OENEXA_SHIELDED`. Keep these aligned with the wallet address catalog. Fee overrides and the live broadcast switch cannot enable native settlement. Monitor `PQC_NATIVE_WITHDRAWAL_REJECTED` by stage. The guard applies to the withdrawal workflow and does not change the low-level RPC transport.

Run `NativeWithdrawalPolicyTest`, `WithdrawalControllerTest` and `WithdrawalDynamicConfigTest` together with the module suite below. There is no schema change. Before rolling back, block native requests and approvals at ingress and reconcile pending records. Keep the hold in place until the deployed path verifies compliance approval, ledger settlement and ONXC transaction signatures and finality.

### Operational settings

- **Fail-Closed Broadcast Gate:** `MultiChainRpcBroadcaster` defaults `CUSTODY_LIVE_BROADCAST_ENABLED` to `false` (verified by `scripts/pre-launch-audit-check.ps1`). Never flip to `true` without verified custody vault keys and testnet/audit sign-off.
- **Security:** `/api/v1/withdrawals/pending` and `/api/v1/withdrawals/*/review` require `ROLE_ADMIN`; user withdrawal & whitelist endpoints require authentication.
- **Env Vars:** `SERVER_PORT`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD`, `FLYWAY_ENABLED`, `KAFKA_BOOTSTRAP_SERVERS`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`, `CUSTODY_LIVE_BROADCAST_ENABLED`.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-withdrawal-service:test :oenexa-withdrawal-service:jacocoTestReport :oenexa-withdrawal-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-withdrawal-service:bootRun
```
