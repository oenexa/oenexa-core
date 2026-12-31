# oenexa-withdrawal-service — Withdrawal requests

**Module type** Java service

## Responsibility

Tracks withdrawal requests, fees and review statuses.

## How it works

1. requestWithdrawal normalizes the asset and network and calculates the request amounts and fees using the service's configured values.
2. The service saves a withdrawal record. Depending on the path it records rejection, a pending review or subsequent lifecycle statuses and publishes the corresponding events.
3. adminReview updates the recorded outcome. Query methods return individual withdrawals, user history and pending approvals.

## Dependencies and behavior

ONXC requests and native approvals are rejected before signing. An existing native request can still be rejected by a reviewer. Direct custody and raw broadcast also enforce the hold. Missing custody cannot create a success hash. A live submission stays `BROADCASTED` pending confirmation. Isolate dry-run events from live settlement. See [policy tests](../../oenexa-withdrawal-service/src/test/java/org/oenexa/withdrawal/service/NativeWithdrawalPolicyTest.java) and the [operating notes](../../oenexa-withdrawal-service/README.md).

Status values describe the stored workflow. The reviewed implementation also uses a local asset price and fee table, so its values are not automatically live market prices.

## Code references

- [WithdrawalServiceImpl.java](../../oenexa-withdrawal-service/src/main/java/org/oenexa/withdrawal/service/WithdrawalServiceImpl.java)
- [WithdrawalController.java](../../oenexa-withdrawal-service/src/main/java/org/oenexa/withdrawal/controller/WithdrawalController.java)

[Module index](README.md)

