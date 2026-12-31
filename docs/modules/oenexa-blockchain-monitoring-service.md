# oenexa-blockchain-monitoring-service — Deposit tracking

**Module type** Java service

## Responsibility

Tracks observed deposits against registered addresses and confirmation counts.

## How it works

1. registerAddress stores or updates the monitored address and its user, wallet and currency association.
2. processDetectedTransaction looks up the destination and returns an existing deposit if the same transaction was already recorded. Unmatched destinations are ignored.
3. For a new match, it resolves the chain confirmation threshold, creates a DETECTED record and exposes methods to update confirmations and query deposits.

## Dependencies and behavior

The [ONXC scanner](../../oenexa-blockchain-monitoring-service/src/main/java/org/oenexa/monitoring/scanner/OenexaNodeScanner.java) validates the requested height and transaction count before returning observations. A malformed block raises an error before the service advances its checkpoint. An empty block is valid when the count is zero. A transfer observation does not prove execution success.

Native registration and simulation are rejected. For existing watches, a native match stays at `DETECTED` without payment events. Confirmation checks the recorded asset, network and current watch. If the watch is missing, reconcile it before retrying. See the [worked example](../development-process/08-repository-logic.md) and [scanner tests](../../oenexa-blockchain-monitoring-service/src/test/java/org/oenexa/monitoring/scanner/OenexaNodeScannerTest.java).

Uses monitored-address, chain and deposit repositories and a deposit event publisher. The service also provides a simulated-deposit path.

## Diagnose a missing transfer

| Scanner | Decision to inspect | Regression suite |
| --- | --- | --- |
| [Bitcoin](../../oenexa-blockchain-monitoring-service/src/main/java/org/oenexa/monitoring/scanner/BitcoinNodeScanner.java) | Inspect outputs and their script destinations. Check the per-destination sum at eight decimal places. | [Tests](../../oenexa-blockchain-monitoring-service/src/test/java/org/oenexa/monitoring/scanner/BitcoinNodeScannerTest.java) |
| [EVM](../../oenexa-blockchain-monitoring-service/src/main/java/org/oenexa/monitoring/scanner/EvmNodeScanner.java) | Require a receipt matching the transaction and block. Skip failed receipts. Check both the chain allowlist and catalog for token transfers. | [Tests](../../oenexa-blockchain-monitoring-service/src/test/java/org/oenexa/monitoring/scanner/EvmNodeScannerTest.java) |
| [Solana](../../oenexa-blockchain-monitoring-service/src/main/java/org/oenexa/monitoring/scanner/SolanaNodeScanner.java) | Check whether a skipped slot was corroborated. Compare lamports separately from checked token transfers and their mint decimals. | [Tests](../../oenexa-blockchain-monitoring-service/src/test/java/org/oenexa/monitoring/scanner/SolanaNodeScannerTest.java) |
| [Tron](../../oenexa-blockchain-monitoring-service/src/main/java/org/oenexa/monitoring/scanner/TronNodeScanner.java) | Require a successful contract result. The scanner follows the first native TransferContract and converts sun to TRX. | [Tests](../../oenexa-blockchain-monitoring-service/src/test/java/org/oenexa/monitoring/scanner/TronNodeScannerTest.java) |
| [ONXC](../../oenexa-blockchain-monitoring-service/src/main/java/org/oenexa/monitoring/scanner/OenexaNodeScanner.java) | Check the declared transaction count and unsigned nano amount. Positive type 1 entries remain observations without a receipt. | [Tests](../../oenexa-blockchain-monitoring-service/src/test/java/org/oenexa/monitoring/scanner/OenexaNodeScannerTest.java) |

When diagnosing a gap, capture the last verified height, next requested height and node response classification. Avoid logging full RPC URLs or payment bodies. Confirm that the scanner returned a valid block before inspecting address matching and event publication.

For native ONXC only, both node height methods return a count including genesis. The scanner maps count 8 to index 7, count 1 to genesis and count 0 to unavailable. Monitor `ONXC_HEIGHT_UNAVAILABLE` and `ONXC_BLOCK_REJECTED`. Check the endpoint against a fixed block before rollout. Standard EVM providers have a different contract. Run the monitoring test and coverage tasks before release. If a provider disagrees, pause scanning and restore the previous compatible scanner and endpoint together. Reconcile checkpoints against stored hashes without editing balances.

## Code references

- [DepositProcessingServiceImpl.java](../../oenexa-blockchain-monitoring-service/src/main/java/org/oenexa/monitoring/service/DepositProcessingServiceImpl.java)

[Module index](README.md)

