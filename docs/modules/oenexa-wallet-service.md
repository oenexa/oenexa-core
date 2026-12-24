# oenexa-wallet-service — Wallet balances and history

**Module type** Java service

## Responsibility

Maintains wallet records, balances and transaction views for supported asset operations.

## How it works

1. WalletTransferAndLockService loads the source and destination wallets, checks their status and currency, and checks the available amount.
2. An internal transfer updates both balance records, then saves paired TRANSFER_OUT and TRANSFER_IN history entries with one transfer UUID.
3. Lock and unlock operations move amounts between available and locked balances. The deposit and withdrawal service handles the corresponding request and history flows.

## Dependencies and behavior

The wallet service uses its own repositories and transaction annotations. The separate ledger service owns its journal records. This page covers balance and history behavior.

## Code references

- [WalletTransferAndLockService.java](../../oenexa-wallet-service/src/main/java/org/oenexa/wallet/service/WalletTransferAndLockService.java)
- [WalletDepositAndWithdrawalService.java](../../oenexa-wallet-service/src/main/java/org/oenexa/wallet/service/WalletDepositAndWithdrawalService.java)
- [WalletController.java](../../oenexa-wallet-service/src/main/java/org/oenexa/wallet/controller/WalletController.java)

[Module index](README.md)

