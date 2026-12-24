package org.oenexa.risk.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.risk.dto.MarginEvaluationRequest;
import org.oenexa.risk.dto.WithdrawalRiskRequest;
import org.oenexa.risk.model.MarginHealthReport;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RiskScoringServiceImpl: Null-Fallback Edge Branches for 100% JaCoCo")
class RiskScoringEdgeCoverageTest {

    @Test
    @DisplayName("Given null dailyWithdrawalTotal with positive dailyLimit, when evaluating withdrawal risk, then defaults prior total to zero")
    void givenNullDailyWithdrawalTotal_whenEvaluatingWithdrawalRisk_thenDefaultsToZero() {
        RiskScoringServiceImpl service = new RiskScoringServiceImpl();
        WithdrawalRiskRequest req = WithdrawalRiskRequest.builder()
                .userId(42L)
                .amount(new BigDecimal("100.00"))
                .dailyLimit(new BigDecimal("10000.00"))
                .dailyWithdrawalTotal(null)
                .addressWhitelistedHours(48)
                .build();

        var assessment = service.evaluateWithdrawalRisk(req);
        assertNotNull(assessment);
        assertEquals(new BigDecimal("0.0500"), assessment.getScore());
    }

    @Test
    @DisplayName("Given null borrowedAmount with positive equity, when evaluating margin health, then defaults debt to zero and returns HEALTHY")
    void givenNullBorrowedAmount_whenEvaluatingMarginHealth_thenReturnsHealthy() {
        RiskScoringServiceImpl service = new RiskScoringServiceImpl();
        MarginEvaluationRequest req = MarginEvaluationRequest.builder()
                .userId(42L)
                .portfolioEquity(new BigDecimal("5000.00"))
                .borrowedAmount(null)
                .maintenanceMarginRequirement(new BigDecimal("0.05"))
                .build();

        var report = service.evaluateMarginHealth(req);
        assertEquals(MarginHealthReport.MarginStatus.HEALTHY, report.getStatus());
        assertFalse(report.isLiquidationRequired());
    }
}
