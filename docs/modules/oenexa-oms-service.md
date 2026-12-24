# oenexa-oms-service — Order management

**Module type** Java service

## Responsibility

Tracks parent orders, child orders and execution records.

## How it works

1. createOrder normalizes the symbol, resolves an estimated price when none is supplied and calculates the amount to lock.
2. It saves an OPEN parent order and publishes an order created event. Market and limit orders call executeSorSplit.
3. executeSorSplit assigns fixed venue weights, constructs child orders and executions, calculates VWAP and fees, and saves the parent as FILLED.

## Dependencies and behavior

The reviewed split method creates filled records using calculated venue prices. Its records do not establish that an external venue filled the order.

## Code references

- [OmsOrderServiceImpl.java](../../oenexa-oms-service/src/main/java/org/oenexa/oms/service/OmsOrderServiceImpl.java)
- [OmsOrderController.java](../../oenexa-oms-service/src/main/java/org/oenexa/oms/controller/OmsOrderController.java)

[Module index](README.md)

