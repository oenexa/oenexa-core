# oenexa-portfolio-service — Portfolio positions

**Module type** Java service

## Responsibility

Tracks per-user positions, cost basis and realized profit or loss.

## How it works

1. recordTrade normalizes the symbol and loads or creates a position for the user.
2. Buy records create a lot and update quantity, cost basis and average entry price.
3. Sell records consume open lots in FIFO order, update realized P&L and recalculate the remaining cost basis. The service publishes a position change.

## Dependencies and behavior

Uses position and lot repositories. The class also maintains an in-memory price map with initial values, so valuation depends on how that map is updated.

## Code references

- [PortfolioServiceImpl.java](../../oenexa-portfolio-service/src/main/java/org/oenexa/portfolio/service/PortfolioServiceImpl.java)

[Module index](README.md)

