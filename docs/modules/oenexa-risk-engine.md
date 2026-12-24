# oenexa-risk-engine — Financial risk scoring

**Module type** Java service

## Responsibility

Produces a risk assessment from supplied transaction, withdrawal or margin inputs.

## How it works

1. evaluateTransactionRisk checks the request amount and starts with a base score.
2. It adds factors for conditions such as amount relative to historical average, transaction velocity and a new recipient. The result is capped and mapped to a level and recommendation.
3. evaluateWithdrawalRisk uses supplied withdrawal history and limit information to calculate a separate assessment.

## Dependencies and behavior

RiskScoringServiceImpl returns a score, factors, level and recommendation. The scoring method evaluates the supplied inputs; callers own the subsequent business action.

## Code references

- [RiskScoringServiceImpl.java](../../oenexa-risk-engine/src/main/java/org/oenexa/risk/service/impl/RiskScoringServiceImpl.java)
- [RiskController.java](../../oenexa-risk-engine/src/main/java/org/oenexa/risk/controller/RiskController.java)

[Module index](README.md)

