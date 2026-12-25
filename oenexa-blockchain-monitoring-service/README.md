# `oenexa-blockchain-monitoring-service` — Developer Notes

Multi-chain node RPC scanner and deposit monitoring service tracking monitored chains, watched deposit addresses, block confirmations, and emitting deposit lifecycle events.

| Attribute | Value |
| :--- | :--- |
| **Module Type** | Spring Boot Service |
| **Default Port** | `${SERVER_PORT:8106}` (`docker-compose.prod.yml` overrides `SERVER_PORT=8088`) |
| **Base Package** | `org.oenexa.monitoring` |
| **Database** | MySQL (`${SPRING_DATASOURCE_URL}`), Flyway `${FLYWAY_ENABLED:false}`, `ddl-auto: validate` |
| **Event Bus** | Apache Kafka (`${SPRING_KAFKA_BOOTSTRAP_SERVERS}`) |
| **Docker Compose** | `Dockerfile.monitoring` (`docker-compose.prod.yml` service `blockchain-monitoring-service`) |
| **Further Reading** | [Module Guide](../docs/modules/oenexa-blockchain-monitoring-service.md) • [Development Plan](../docs/module-plans/oenexa-blockchain-monitoring-service-plan.md) |

---

## Node response validation

The ONXC scanner follows the sibling node's `BlockInfo` and `TxInfo` formats. It accepts a missing transaction array only for a zero count. Heights must match the request. The scanner validates hash and address formats, rejects repeated transaction hashes and converts unsigned 64-bit nano-ONXC values to exact nine-place amounts. Only positive type 1 transfers become observations. The block response contains no receipt, so `isSuccess` stays false until independently verified. Native settlement remains blocked.

The scanner tries the node's Ethereum-named aliases only for method-not-found errors. These aliases must return the same ONXC block format. An unavailable or inconsistent block raises an exception before deposit processing or checkpoint updates. Investigate `ONXC_HEIGHT_UNAVAILABLE` and `ONXC_BLOCK_REJECTED` against a trusted node. Retry from the last verified height without manually advancing the checkpoint. Run `OenexaNodeScannerTest` and `BlockchainScannerTest` with the full module suite. Before reverting scanner changes, pause polling and reconcile any gaps against the original block hashes.

`BitcoinNodeScanner`, `EvmNodeScanner`, `SolanaNodeScanner`, and `TronNodeScanner` enforce the same fail-closed block validation before any checkpoint update:
- **Bitcoin (`BTC_HEIGHT_UNAVAILABLE`, `BTC_BLOCK_REJECTED`):** verifies `getblockhash` and `getblock` height/hash identity, `nTx` count, unique 64-hex `txid`s, and exact satoshi precision (at most 8 decimal places, bounded to `0..21_000_000` BTC). Multiple outputs to the same destination within one transaction are aggregated; malformed outputs reject the entire block without partial deposits.
- **EVM (`EVM_HEIGHT_UNAVAILABLE`, `EVM_BLOCK_REJECTED`):** requires canonical EIP-1474 hex quantities (no leading zeros, unsigned 256-bit amounts, non-negative 64-bit block numbers) and fetches `eth_getTransactionReceipt` for every transaction, binding `transactionHash`, `blockHash`, `blockNumber`, and `status`. Reverted (`0x0`) transactions are skipped. ERC-20 deposits are never credited from calldata alone; they require non-removed `Transfer` logs emitted by chain-scoped contracts registered in `CoinCatalog`.
- **Solana (`SOLANA_SLOT_UNAVAILABLE`, `SOLANA_BLOCK_REJECTED`):** polls finalized slots, requires Base58 blockhashes/signatures/addresses, explicit `meta.err` fields, and unsigned 64-bit lamports at nine decimal places. Unverified `spl-token` transfers without a known mint and matching decimals (`transferChecked` allowlist) are ignored. Skipped slots (`-32007`) advance only after `getBlocksWithLimit` and the next finalized block confirm `parentSlot < skippedSlot`.
- **TRON (`TRON_HEIGHT_UNAVAILABLE`, `TRON_BLOCK_REJECTED`):** parses HTTP payloads with duplicate-key and trailing-token rejection, validates `blockID` and `block_header.raw_data.number`, requires `ret[0].contractRet == "SUCCESS"`, converts unsigned 64-bit sun values at six decimal places for `TransferContract`, and ignores unverified `TriggerSmartContract` calldata.

`DefaultRpcClientProvider` uses Jackson to read one JSON value per RPC response. Blank bodies, malformed JSON, duplicate keys at any depth and trailing values return the existing unavailable-response signal (`null`). The HTTP GET method still returns raw text. Neither transport establishes chain finality. Keep native settlement blocked and reconcile missed blocks before resuming confirmation jobs.

Debug events `CHAIN_RPC_FAILED` and `CHAIN_HTTP_GET_FAILED` report only the exception class to avoid recording endpoint credentials. If a node starts returning rejected data, isolate it and verify its response format. Run `./gradlew :oenexa-blockchain-monitoring-service:test --tests '*DefaultRpcClientProviderTest'` for local loopback checks, then rerun the full suite (`BitcoinNodeScannerTest`, `EvmNodeScannerTest`, `SolanaNodeScannerTest`, `TronNodeScannerTest`, `OenexaNodeScannerTest`, `BlockchainScannerTest`, `BlockchainMonitoringServiceTest`, `DepositProcessingServiceTest`, `CustodyWatchAddressServiceTest`, `DepositControllerTest`, `MonitoringControllerTest`) before measuring coverage.

No schema or dependency change is required. Before reverting the client, pause affected scanners and preserve their last verified heights. Validate the replacement node before replaying affected blocks.

## Key Components

- **Controllers:**
  - `MonitoringController` (`/api/v1/monitoring`) — `GET /chains`, `GET /chains/{blockchain}`, `POST /chains/{blockchain}/scan/{blockNumber}`, `POST /scan-all`, `POST /check-confirmations`, `POST /addresses`, `GET /addresses/user/{userId}`.
  - `DepositController` (`/api/v1/deposits`) — `GET /`, `GET /tx/{txHash}`, `GET /{depositId}`, `POST /simulate`, `POST /tx/{txHash}/confirm`.
- **Scanners (`org.oenexa.monitoring.scanner`)**: `BlockchainScannerRegistry`, `BlockchainNodeScanner`, `OenexaNodeScanner`, `BitcoinNodeScanner`, `EvmNodeScanner`, `SolanaNodeScanner`, `TronNodeScanner`, `RpcClientProvider`, `DefaultRpcClientProvider`.
- **Services:** `BlockchainMonitoringService` / `Impl` (per-chain RPC URLs configurable via `oenexa.blockchain.rpc.*`), `DepositProcessingService` / `Impl`, `CustodyWatchAddressService`.
- **Entities & Migrations:** `MonitoredChainEntity`, `MonitoredAddressEntity`, `BlockchainDepositEntity`, `ChainType`, `DepositStatus` and `V1__init_monitoring_schema.sql` (`monitored_chains`).

---

## Kafka Integrations

- **Publishes (`KafkaDepositEventPublisher`):** `DEPOSIT_DETECTED`, `DEPOSIT_PENDING`, `DEPOSIT_CONFIRMED`, `WALLET_DEPOSIT_COMPLETED`, `BALANCE_UPDATED`, `DEPOSIT_FAILED`.
- **Consumes (`WalletAddressEventConsumer`, `@Profile("!test")`):** `EventTopics.WALLET_ADDRESS_GENERATED` / `wallet.address.generated` / `wallet.assigned` with group `${oenexa.kafka.monitoring.address-watcher-group:oenexa-monitoring-address-watcher-group}`.

---

## Configuration & Gotchas

- **Env Vars:** `SERVER_PORT`, `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, `SPRING_DATASOURCE_PASSWORD`, `FLYWAY_ENABLED`, `SPRING_KAFKA_BOOTSTRAP_SERVERS`, `JWT_SECRET`, `JWT_ISSUER`, `JWT_PUBLIC_KEY_PEM`, `OENEXA_GATEWAY_TRUST_SECRET`, plus `oenexa.blockchain.rpc.*` overrides for production RPC endpoints.
- **Security:** `GET /api/v1/monitoring/chains/**` and `/actuator/health/**` are public; admin scan/simulation endpoints require `ROLE_ADMIN`; `/api/v1/deposits/**` requires authentication.

---

## Build, Test & Run

```powershell
.\gradlew.bat :oenexa-blockchain-monitoring-service:test :oenexa-blockchain-monitoring-service:jacocoTestReport :oenexa-blockchain-monitoring-service:jacocoTestCoverageVerification
.\gradlew.bat :oenexa-blockchain-monitoring-service:bootRun
```
