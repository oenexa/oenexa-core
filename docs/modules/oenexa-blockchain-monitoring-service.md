# oenexa-blockchain-monitoring-service — Deposit tracking

**Module type** Java service

## Responsibility

Tracks observed deposits against registered addresses and confirmation counts.

## How it works

1. registerAddress stores or updates the monitored address and its user, wallet and currency association.
2. processDetectedTransaction looks up the destination and returns an existing deposit if the same transaction was already recorded. Unmatched destinations are ignored.
3. For a new match, it resolves the chain confirmation threshold, creates a DETECTED record and exposes methods to update confirmations and query deposits.

## Dependencies and behavior

Uses monitored-address, chain and deposit repositories and a deposit event publisher. The service also provides a simulated-deposit path.

## Code references

- [DepositProcessingServiceImpl.java](../../oenexa-blockchain-monitoring-service/src/main/java/org/oenexa/monitoring/service/DepositProcessingServiceImpl.java)

[Module index](README.md)

