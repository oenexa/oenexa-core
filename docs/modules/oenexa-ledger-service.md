# oenexa-ledger-service — Ledger journals

**Module type** Java service

## Responsibility

Records double-entry journals and provides balance and reconciliation queries.

## How it works

1. LedgerServiceImpl delegates account queries to LedgerAccountService and postings to LedgerPostingService.
2. Posting methods check the amount and look for an existing journal by reference. A deposit creates entries against the system reserve and user account, then saves the journal.
3. The posting service publishes a platform event. LedgerQueryAndReconciliationService provides journal mapping and reconciliation queries.

## Dependencies and behavior

For a chain deposit or withdrawal, inspect the [event consumer](../../oenexa-ledger-service/src/main/java/org/oenexa/ledger/kafka/consumer/LedgerEventConsumer.java) before the posting service. The listener checks both event and payload identifiers. Direct ONXC credit and debit requests are blocked before account creation. Compare the journal and entry counts before and after a rejected request in [LedgerServiceTest](../../oenexa-ledger-service/src/test/java/org/oenexa/ledger/service/LedgerServiceTest.java). Verify broker retention separately before replaying any rejected message.

The facade also exposes withdrawal, trade transfer, lock and unlock postings. Database transactions do not by themselves establish delivery of an external event.

## Code references

- [LedgerServiceImpl.java](../../oenexa-ledger-service/src/main/java/org/oenexa/ledger/service/LedgerServiceImpl.java)
- [LedgerPostingService.java](../../oenexa-ledger-service/src/main/java/org/oenexa/ledger/service/LedgerPostingService.java)

[Module index](README.md)

