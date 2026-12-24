# oenexa-analytics-service — Platform analytics

**Module type** Java service

## Responsibility

Aggregates stored platform, trading-volume and revenue metrics.

## How it works

1. getPlatformMetrics reads the latest daily metric. When no record exists it builds a default response source.
2. Trading volume and revenue queries read their respective repositories. getAnalyticsOverview combines the platform, volume and revenue responses.
3. ingestTrade and ingestRevenue update the stored metric views from incoming requests.
4. Revenue is grouped by period. Incoming currency values are trimmed and uppercased, with USDT used for a missing or blank value. An event with a different currency from the existing period is rejected before the totals are changed.

## Dependencies and behavior

Default values in the source include a platform uptime percentage even when no daily record exists. Consumers should distinguish defaults from observed measurements.

Each revenue period currently holds one currency. No conversion is performed. Existing records that already contain mixed amounts require separate reconciliation. The current net profit calculation uses a fixed 85% assumption.

For rollback, revert the currency validation change and its tests. There is no schema change. Review any rejected events before retrying them with the correct period and currency.

## Code references

- [AnalyticsServiceImpl.java](../../oenexa-analytics-service/src/main/java/org/oenexa/analytics/service/impl/AnalyticsServiceImpl.java)
- [AnalyticsController.java](../../oenexa-analytics-service/src/main/java/org/oenexa/analytics/controller/AnalyticsController.java)

[Module index](README.md)

