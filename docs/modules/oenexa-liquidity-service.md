# oenexa-liquidity-service — Liquidity estimates

**Module type** Java service

## Responsibility

Aggregates venue information and computes route estimates for a requested quantity.

## How it works

1. resolvePrice checks a short lived cache, then tries the internal market data service and an external price source where applicable. Fallback prices are also defined.
2. estimateRoute sorts venues by taker fee, allocates quantity using fixed weights and calculates estimated prices, fees and VWAP.
3. executeRoute turns the estimate slices into child execution records and publishes an order executed result.

## Dependencies and behavior

The execution method builds FILLED child results from estimates. The reviewed method does not show venue order submission, so these results should not be described as confirmed exchange fills.

## Code references

- [LiquidityAggregationServiceImpl.java](../../oenexa-liquidity-service/src/main/java/org/oenexa/liquidity/service/LiquidityAggregationServiceImpl.java)

[Module index](README.md)

