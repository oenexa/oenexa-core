# oenexa-banking-service — Banking transfers

**Module type** Java service

## Responsibility

Stores beneficiary and transfer records and provides bank deposit and withdrawal workflows.

## How it works

1. BankingServiceImpl delegates IBAN normalization and validation to BankingValidationAndRailHelper and returns structured validation results.
2. initiateTransfer accepts the user, account, beneficiary, amount, currency and direction, then maps the saved transfer into a response.
3. Other methods return deposit instructions, confirm a bank deposit, initiate a bank withdrawal and manage beneficiaries.

## Dependencies and behavior

Uses beneficiary, transfer and bank ledger repositories. The source documents application records and rail handling; external bank completion must be checked separately.

## Code references

- [BankingServiceImpl.java](../../oenexa-banking-service/src/main/java/org/oenexa/banking/service/impl/BankingServiceImpl.java)

[Module index](README.md)

