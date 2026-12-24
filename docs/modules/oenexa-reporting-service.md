# oenexa-reporting-service — Financial reports

**Module type** Java service

## Responsibility

Creates and retrieves tax, profit and loss, and institutional export report records.

## How it works

1. generateTaxReport checks required inputs and calculates gains from the supplied proceeds and cost basis.
2. The implementation uses supplied short-term figures when present. Its fallback splits gains using a fixed percentage and applies a fixed rate in the calculation.
3. generateProfitLossReport uses supplied P&L, fee and trade counts to calculate net profit and win rate. Report records are mapped to response DTOs.

## Dependencies and behavior

The fixed assumptions are implementation defaults. The output is not a determination of applicable tax rules. Some methods also allow operation without a repository in the no-argument constructor.

## Code references

- [ReportServiceImpl.java](../../oenexa-reporting-service/src/main/java/org/oenexa/reporting/service/impl/ReportServiceImpl.java)
- [ReportController.java](../../oenexa-reporting-service/src/main/java/org/oenexa/reporting/controller/ReportController.java)

[Module index](README.md)

