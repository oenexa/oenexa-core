# oenexa-market-data-service — Market data views

**Module type** Java service

## Responsibility

Serves tickers, order books, recent trades, candles and 24-hour statistics.

## How it works

1. MarketDataServiceImpl normalizes symbols and checks bounded caches. On a ticker miss it tries PriceFeedService and can generate a fallback ticker.
2. Order book and recent trade queries request feed data and limit the returned depth or count. The service also accepts ticker and order book updates.
3. getKlines currently generates hourly synthetic candles from the current ticker price. It records the requested interval in each response.

## Dependencies and behavior

The source includes synthetic fallbacks. Candle values and interval labels should not be treated as historical observations without checking the implementation.

## Code references

- [MarketDataServiceImpl.java](../../oenexa-market-data-service/src/main/java/org/oenexa/marketdata/service/impl/MarketDataServiceImpl.java)
- [InstitutionalPriceFeedServiceImpl.java](../../oenexa-market-data-service/src/main/java/org/oenexa/marketdata/service/impl/InstitutionalPriceFeedServiceImpl.java)

[Module index](README.md)

