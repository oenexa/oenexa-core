# Developer field guide to the 44 local repositories

Reviewed 2026-12-31. Start with the symptom below, then find the repository by name. Each entry gives the local revision, the first implementation or policy file to read, and a companion test or review artifact. Paths start at the named repository root. The checks are suggested investigations. Only the [validation record](#validation-record) reports executed checks.

## Where to start

| Symptom | Trace | Evidence to compare |
| --- | --- | --- |
| A wallet links successfully but funds are unavailable | [Identity](../modules/oenexa-identity-service.md) → [proof verification](../modules/oenexa-security-common.md) → [wallet](../modules/oenexa-wallet-service.md) | Match the authenticated owner, challenge and binding. A successful binding proves possession only. Native settlement remains on hold. |
| A transfer appears in the explorer but no deposit arrives | Node block → [scanner](../modules/oenexa-blockchain-monitoring-service.md) → watch record → [ledger](../modules/oenexa-ledger-service.md) | Compare chain, height, block hash, transaction hash, recipient and currency. Check whether the hold applied before attempting any replay. |
| An order appears filled but inventory differs | [Trading](../modules/oenexa-trading-service.md) → [matching](../modules/oenexa-matching-engine.md) or [venue adapter](../modules/oenexa-exchange-integration-service.md) → [settlement](../modules/oenexa-settlement-service.md) | Identify internal versus venue orders first. Compare order ID, individual fills, fees and journal reference. Submission alone does not establish a fill. |
| Checkout shows paid but delivery has stalled | Customer order → merchant acceptance → payment evidence → driver mission | Trace the order, payment intent and delivery identifiers individually. Inspect retries before issuing a second payment or assignment. |
| A release passed locally but cannot proceed | Workflow → runner → evidence → governance | Match source revision, execution ID, artifact digest and approvers. Recheck the deployed policy version. |

These traces identify places to inspect. Confirm actual wiring at the API, topic or configuration boundary. For example, the TypeScript wallet listener stores its tracking state in process memory. Core uses a separate Java deposit repository. Do not treat either store as proof that the other recorded the transfer.

## Worked example — reconciling one ONXC observation

1. Read the block by height using the node RPC. A response with `tx_count = 0` may omit transactions. A nonzero count without the corresponding records is incomplete. Preserve the last verified height.
2. In Core, inspect `OenexaNodeScanner`. Type 1 with a positive amount is a transfer candidate. Divide the integer nano amount by 1,000,000,000 once. For example, 25,000,000,001 becomes 25.000000001 ONXC. Preserve the original integer for comparison.
3. Match the watch record and check for a prior observation. An unmatched address is ignored. A matched native observation remains `DETECTED`. No confirmation count authorizes release of the hold.
4. If the ledger shows a new native credit, stop replay and reconcile the journal against the source event. Inspect both the envelope and payload for network aliases. Preserve offsets and audit records. Follow the [operational guide](../security/post-quantum-readiness.md) before resuming.
5. For merchant payments, inspect the payment intent separately. An already settled or refunded intent must not be submitted again. Wrapped-token minting has its own bridge permissions, pause state and issuance limits.

## Native height contract under review

The directory below records the original snapshots. Check the following review revisions before comparing live behavior.

1. [Node cba2398](https://github.com/oenexa/oenexa-node/pull/14) reports the number of blocks including genesis through both height methods. Count 8 means the highest stored index is 7. Check the [node change guide](https://github.com/oenexa/oenexa-node/blob/cba23988a6cd6e3b894e447fb948cc9afa6956b8/docs/NODE_CHANGE_GUIDE.md) for parsing, readiness and rollback.
2. [Core monitoring](../modules/oenexa-blockchain-monitoring-service.md) converts the native count once. An empty chain has no tip. Confirm the configured endpoint uses the native contract before rollout.
3. [Explorer 3a8d3b0](https://github.com/oenexa/oenexa-explorer/pull/4) receives a block index directly. Do not subtract one from an event. Reject a negative, fractional or unsafe index.
4. [UI 4c4a3db](https://github.com/oenexa/oenexa-ui/pull/15) reads the count. Both `"42"` and `"0x2a"` mean 42. A chart using demonstration values cannot verify the chain.

Compare the same chain, index and hash across readers. A mismatch calls for investigation before replay. Never infer settlement from the count. Local checks passed for 145 Core monitoring tests, 82 Explorer tests, 186 UI tests and the Node Go suite. These checks ran separately.

## Repository directory

Each check below uses fixtures or an isolated environment. Never supply production keys, broadcast funds or restore over live data. The [Core catalog](../modules/README.md) drills into the 27 Java projects and two Go modules.

### Chain, payments and markets

#### oenexa-core · `a743beb`

Match a chain observation to a watch record and check for a duplicate before saving. Native observations stay on hold.

- Start at `oenexa-blockchain-monitoring-service/src/main/java/org/oenexa/monitoring/service/DepositProcessingServiceImpl.java`.
- Replay the same transfer. Expect one observation and no native credit. See `oenexa-blockchain-monitoring-service/src/test/java/org/oenexa/monitoring/service/DepositProcessingServiceTest.java`.

#### oenexa-node · `c174a3c`

Resolve a requested height to a block and encode its transaction count and transfers. An empty block can omit the array.

- Start at `internal/rpc/api_chain.go`.
- Compare the requested and returned heights. A missing block must not move the scanner checkpoint. See `internal/rpc/rpc_dispatch_test.go`.

#### oenexa-contracts · `830dbc7`

Follow wrapping and redemption through contract balances and events.

- Start at `contracts/WrappedONXC.sol`.
- Reconcile supply with backing before and after a round trip. Check rejected callers. See `src/tests/wrappedAndDex.test.ts`.

#### oenexa-wallet · `c8a322e`

Track monitored addresses and confirmation progress, then inspect the journal separately.

- Start at `src/service/BlockchainDepositListener.ts`.
- Compare one chain reference with both journal legs. A listener event alone cannot establish credit. See `src/tests/doubleEntryLedger.test.ts`.

#### oenexa-pay · `73f414b`

Match payment evidence to the intended payment before merchant settlement.

- Start at `src/service/onChainPaymentVerifier.ts`.
- Try a different recipient and replay the reference. Check for duplicate settlement. See `src/tests/nodePaymentIntegration.test.ts`.

#### oenexa-exchange · `d2fe8a0`

Trace incoming orders through the book, fills and remaining quantity.

- Start at `src/engine/OrderBook.ts`.
- Match a partial fill and reconcile filled plus open quantity to the original order. See `src/tests/exchange.test.ts`.

#### oenexa-market-data · `2560ee8`

Ingest trades into ticker and candle views for a market.

- Start at `src/service/MarketDataService.ts`.
- Use two trades across a candle boundary and check timestamps, volume and closing price. See `src/tests/market-data.test.ts`.

#### oenexa-liquidity · `7aba3cd`

Convert amounts to integer nano units before bridging a swap into ledger entries.

- Start at `src/service/AmmDoubleEntryBridge.ts`.
- Test one nano unit and a large trade. Compare reserves, fees and both sides of the journal. See `src/tests/bigintInvariants.test.ts`.

#### oenexa-validator · `4040c05`

Track registration, heartbeats and missed blocks. Inspect the slashing journal bridge separately.

- Start at `src/service/ValidatorService.ts`.
- Repeat a missed-block report and check how many penalties reach the journal. See `src/tests/validatorSlashing.test.ts`.

#### oenexa-explorer · `c3cc519`

Parse streamed blocks and refresh explorer views as connections change.

- Start at `src/services/blockStream.ts`.
- Reconnect at a known height and compare the display with a direct node read. See `tests/e2e/explorer.spec.ts`.

#### oenexa-ui · `08de290`

Follow local wallet operations through the engine and inspect how the screen handles a failed operation.

- Start at `src/services/quantumWalletEngine.ts`.
- Check cancellation and failure without copying wallet material into logs or issue reports. See `src/services/quantumWalletEngine.test.ts`.

### Identity, platform and AI

#### oenexa-identity · `69cebea`

Follow registration and authentication into session policy. Inspect proof and risk checks before issuing credentials.

- Start at `src/service/IdentityService.ts`.
- Attempt a replay and confirm the session does not gain additional privileges. See `src/tests/passkeyAndRisk.test.ts`.

#### oenexa-design-system · `110ce6b`

Hydrate the in-memory session from the backend and use it to drive navigation.

- Start at `auth-sdk.ts`.
- Refresh after logout and check that stale navigation cannot confer access. See `ecosystem-nav.ts`.

#### oenexa-platform · `0ee0a71`

Trace the release coordinator through its governance and evidence collaborators.

- Start at `packages/ox-engine/src/modules/releaseOrchestrator.ts`.
- Withhold required evidence and inspect the resulting release decision. See `packages/ox-engine/src/tests/oxEngine.test.ts`.

#### oenexa-agents · `c128dee`

Register agents, submit a task and inspect execution state and watchdog decisions.

- Start at `src/service/SwarmService.ts`.
- Test a high-risk request and verify it never acquires an unintended permission. See `src/tests/complianceWatchdog.test.ts`.

#### oenexa-ai-core · `a7da314`

Trace submitted goals through validation, security policy and orchestration.

- Start at `api/src/main/java/com/oenexa/api/controller/AgentController.java`.
- Compare rejected and accepted goals and inspect which downstream actions ran. See `api/src/test/java/com/oenexa/api/CleanArchitectureModulesOrchestrationIntegrationTest.java`.

#### oenexa-ai-web · `5d4959c2`

Follow goal planning, execution and reflection from the UI to the service adapter.

- Start at `src/services/agentEcosystemService.ts`.
- Compare a failed response with any sample data rendered in the UI. See `src/App.test.tsx`.

#### oenexa-rag · `80fc697`

Inspect sanitization before embedding and trace document ingestion and retrieval in RagService.

- Start at `src/service/BankingPiiRedactionGuard.ts`.
- Use synthetic identifiers and check both stored chunks and returned excerpts. See `src/tests/bankingPiiRedaction.test.ts`.

### Architecture, operations and assurance

#### oenexa-architecture · `f5cd8b3`

Use decisions to locate ownership, wire formats and deployment boundaries.

- Start at `adrs/ADR-007-onx-chain-mainnet-hardening-wire-codec-and-cross-chain-bridge.md`.
- Compare the decision with the actual producer and consumer before changing a schema. See `adrs/ADR-002-zero-shared-databases-domain-isolation.md`.

#### oenexa-database · `281169d`

Trace service-specific backup selection, compression, checksum creation and restore.

- Start at `scripts/backup.sh`.
- Use a disposable target. Compare restored records and verify a damaged archive is rejected. See `scripts/test_backup_restore.sh`.

#### oenexa-devops · `82cd069`

Follow the point-in-time recovery drill and the evidence it produces.

- Start at `scripts/dr-pitr-drill.sh`.
- Check recovery time and recovered state against the exercise target in an isolated environment. See `scripts/test_dr_drill.sh`.

#### oenexa-infra · `ee705d0`

Map incoming hosts and paths to upstream services and compare them with container routing.

- Start at `caddy/Caddyfile`.
- Check redirects, cross-origin policy and destination ports in staging. See `caddy/docker-compose.yml`.

#### oenexa-security · `1a8602c`

Map workload restrictions to incident containment and escalation steps.

- Start at `policies/opa-gatekeeper/k8s-security-policies.yaml`.
- Review a denied workload and identify who authorizes recovery. See `playbooks/sev1-incident-response.md`.

#### oenexa-standards · `0fbed93`

Translate a proposed API change into a compatibility decision and review record.

- Start at `api/api-style-guide.md`.
- Show one existing client request and response before accepting a breaking change. See `templates/adr_template.md`.

#### oenexa-docs · `ff4da99`

Trace learner state from browser storage into academy navigation.

- Start at `src/store/academyStore.ts`.
- Reload with empty and existing state and compare the selected lesson. See `tests/e2e/academy.spec.ts`.

#### oenexa-evidence · `2bb3b0c`

Follow a release claim to its indexed artifact and approval record.

- Start at `releases/v1.0.0/14-EVIDENCE-INDEX.md`.
- Compare release identifiers and dates. Historical approval does not cover a new build. See `releases/v1.0.0/15-TRACEABILITY-MATRIX.md`.

### Commerce and delivery

#### oengo-api · `e01dbd8`

Follow commerce ledger operations through the service and its storage boundary.

- Start at `internal/services/ledger_service.go`.
- Compare order references and balanced postings after a retry on a disposable database. See `internal/db/migration_test.go`.

#### oengo-web · `5117e24`

Trace the selected payment rail through checkout and the API client.

- Start at `src/components/checkout/TriRailPaymentSelector.tsx`.
- Cancel checkout and check the server order before retrying payment. See `src/types/payment.ts`.

#### oengo-customer · `7d183af`

Create an order and inspect status transitions and lookup behavior.

- Start at `src/service/CustomerOrderService.ts`.
- Compare owner and order ID after a repeated submission. See `src/tests/customer.test.ts`.

#### oengo-merchant · `b9fe66e`

Register a store, add menu items and inspect acceptance of incoming orders.

- Start at `src/service/MerchantService.ts`.
- Check that one order changes the correct store’s revenue only once. See `src/tests/merchant.test.ts`.

#### oengo-driver · `f6dd37d`

Trace driver availability, mission acceptance and outgoing events.

- Start at `src/service/DriverService.ts`.
- Attempt competing assignments and reconcile the mission owner. See `src/tests/driver.test.ts`.

#### oengo-admin · `df9470f`

Inspect merchant verification applications, disputes and administrative events.

- Start at `src/service/CommerceAdminService.ts`.
- Check that a decision records the relevant case and does not affect a different merchant. See `src/tests/admin.test.ts`.

### Engineering platform

#### ox-agent · `cfaae86`

Trace action requests through permission checks and audit recording.

- Start at `internal/agent/service.go`.
- Attempt a restricted deployment using a test identity and check the denial record. See `internal/agent/service_test.go`.

#### ox-api · `bf50fb0`

Resolve a route in the gateway registry and inspect middleware before dispatch.

- Start at `internal/gateway/gateway.go`.
- Compare an unknown route with an authenticated request to a configured service. See `testing/api_test.go`.

#### ox-engine · `e3b2803`

Follow CLI command dispatch and identify which operations invoke remote services.

- Start at `cmd/ox/api_commands.go`.
- Compare exit status with the server record before retrying a failed command. See `testing/engine_test.go`.

#### ox-evidence · `4bff394`

Seal evidence, retrieve it and verify its recorded signature.

- Start at `internal/evidence/store.go`.
- Check that changing the record invalidates verification and compare the persistent store separately. See `internal/evidence/store_test.go`.

#### ox-governance · `ccfbe14`

Evaluate a release against policy and review evidence.

- Start at `internal/governance/enforcer.go`.
- Remove an approval from a fixture and check the rejection reason. See `internal/governance/enforcer_test.go`.

#### ox-identity · `81238f9`

Trace passkey and OAuth state through persistent identity operations.

- Start at `internal/identity/pg_passkey_oauth.go`.
- Confirm expired or reused challenges cannot create a session. See `internal/identity/service_test.go`.

#### ox-monitor · `2749e26`

Follow counters, spans, logs and audit records through ingestion and query.

- Start at `internal/telemetry/collector.go`.
- Correlate one operation across its trace and audit records without including credentials. See `internal/telemetry/collector_test.go`.

#### ox-repository · `490694c`

Trace stored branch protections to repository operations and review checks.

- Start at `internal/repo/pg_branch_protection.go`.
- Compare allowed and denied updates against the same protected reference. See `internal/repo/m6_protection_test.go`.

#### ox-runner · `6cd0231`

Follow execution through the selected runner, retry handling and output redaction.

- Start at `pkg/runner/runner.go`.
- Use synthetic markers to check redaction on both success and failure. See `pkg/runner/runner_test.go`.

#### ox-security · `27dbd60`

Build dependency relationships and inspect their use in security evaluation.

- Start at `internal/security/dependency_graph.go`.
- Compare the affected paths before and after removing a dependency in a fixture. See `internal/security/dependency_graph_test.go`.

#### ox-ui · `ed91b2a`

Trace pull request state from the client adapter into the repository console.

- Start at `components/repo/PullRequestsTab.tsx`.
- Refresh a changed review and compare displayed actions with server permissions. See `__tests__/console.test.ts`.

#### ox-workflow · `cf94f72`

Parse the workflow, expand the matrix and evaluate conditions before running jobs.

- Start at `internal/workflow/parser.go`.
- Check skipped dependencies and retries against the expected execution graph. See `internal/workflow/engine_test.go`.

## Validation record

On 2026-12-31, Core at `a743beb` passed 445 tests across security-common (122), wallet (118), withdrawal (46), blockchain monitoring (140) and ledger (19). None failed or were skipped. All five configured JaCoCo reports recorded 100% instruction coverage. See the [reproduction steps](../security/post-quantum-readiness.md). The other repositories received source review only.

The revision beside each repository identifies a local snapshot. All 88 referenced paths were checked against their respective revisions. A companion file can be a related test, policy or configuration rather than a test of the entire flow. This inventory does not establish deployed connectivity or certification.

To repeat the source review from the parent directory, use `git -C <repository> show <revision>:<path>`. Review changes with `git -C <repository> diff <revision>..HEAD -- <path>`. Keep the old revision visible until the producer, consumer and negative case have been checked together. Use [Core testing notes](../testing/README.md) for module-specific commands.

To update the guide, change the relevant entry, record the new source revision and check the companion file. Keep runtime results separate from review recommendations. To roll back a documentation error, revert the guide commit and its index changes together. No schema, runtime or deployment change is required.
