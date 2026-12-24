# Module development plan

Develop one bounded behavior at a time. Start with a failing Given–When–Then test, implement the smallest change, then run the module tests and coverage verification. Record the results and update the module guide before moving on.

| Step | Module | Scope and acceptance criteria |
| --- | --- | --- |
| 1 | [Analytics](oenexa-analytics-service.md) | Prevent aggregation of different currencies into one revenue period. Test normalization, defaults and rejection without changing stored totals. |
| 2 | [Market data](oenexa-market-data-service.md) | Define time-window and price-source semantics for one metric, then test boundary cases against the agreed definition. |
| 3 | [Reporting](oenexa-reporting-service.md) | Make report calculation inputs and assumptions explicit for one report type, with tests for missing and boundary values. |
| 4 | [Asset catalog](oenexa-asset-service.md) | Select one catalog operation and verify its observable behavior and persistence with focused tests. |
| 5 | [Portfolio](oenexa-portfolio-service.md) | Select one position calculation, document its inputs and add tests for empty and partial positions. |

Steps after the first are proposals. Review the current implementation and agree on the behavior before implementing each one. Changes should remain independently reversible and should not modify production data.

## First increment

Revenue records are unique by period. The analytics service now rejects an event when its currency differs from that period's currency. Missing or blank currency defaults to USDT. The change does not convert currency or repair historical records.

Run the analytics module tests and JaCoCo verification from the repository root with `./gradlew :oenexa-analytics-service:test :oenexa-analytics-service:jacocoTestReport :oenexa-analytics-service:jacocoTestCoverageVerification` (use `gradlew.bat` on Windows). Revert the service change and corresponding tests and documentation to roll back. No migration is required.

## Validation evidence

The analytics module run passed 31 tests with zero failures, errors or skips. JaCoCo reported 863 covered instructions and 76 covered branches, with zero missed in either counter. Coverage uses the exclusions configured in the root build. The generated reports are under `oenexa-analytics-service/build/reports/`.

The tests also document how existing trade calculations behave with invalid stored values. Those values are not repaired by this increment. A later change should define how to handle invalid metric records before updating them.
