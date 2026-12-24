# oenexa-ledger-service — Ledger journals

**Module type** Java service

## Responsibility

Records double-entry journals and provides balance and reconciliation queries.

## How it works

1. LedgerServiceImpl delegates account queries to LedgerAccountService and postings to LedgerPostingService.
2. Posting methods check the amount and look for an existing journal by reference. A deposit creates entries against the system reserve and user account, then saves the journal.
3. The posting service publishes a platform event. LedgerQueryAndReconciliationService provides journal mapping and reconciliation queries.

## Dependencies and behavior

The facade also exposes withdrawal, trade transfer, lock and unlock postings. Database transactions do not by themselves establish delivery of an external event.

## Code references

- [LedgerServiceImpl.java](../../oenexa-ledger-service/src/main/java/org/oenexa/ledger/service/LedgerServiceImpl.java)
- [LedgerPostingService.java](../../oenexa-ledger-service/src/main/java/org/oenexa/ledger/service/LedgerPostingService.java)

[Module index](README.md)

