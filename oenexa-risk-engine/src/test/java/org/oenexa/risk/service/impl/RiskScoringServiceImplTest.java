package org.oenexa.risk.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.risk.dto.MarginEvaluationRequest;
import org.oenexa.risk.dto.TransactionRiskRequest;
import org.oenexa.risk.dto.WithdrawalRiskRequest;
import org.oenexa.risk.model.MarginHealthReport;
import org.oenexa.risk.model.RiskAssessment;
import org.oenexa.risk.model.RiskLevel;
import org.oenexa.risk.model.RiskRecommendation;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RiskScoringServiceImpl Test Suite - Zero Mockito")
class RiskScoringServiceImplTest {

    private RiskScoringServiceImpl riskService;

    @BeforeEach
    void setUp() {
        riskService = new RiskScoringServiceImpl();
    }

    @Test
    @DisplayName("Given low-value transaction with established recipient, When evaluated, Then return LOW risk and APPROVE")
    void testEvaluateTransactionRisk_LowRisk() {
        TransactionRiskRequest request = TransactionRiskRequest.builder()
                .userId(101L)
                .amount(new BigDecimal("250.00"))
                .currency("USDT")
                .counterpartyAddress("0x1234567890abcdef")
                .velocityPerHour(2)
                .isNewRecipient(false)
                .userHistoricalAverage(new BigDecimal("300.00"))
                .build();

        RiskAssessment assessment = riskService.evaluateTransactionRisk(request);

        assertNotNull(assessment);
        assertNotNull(assessment.getAssessmentId());
        assertEquals(RiskLevel.LOW, assessment.getLevel());
        assertEquals(RiskRecommendation.APPROVE, assessment.getRecommendation());
        assertTrue(assessment.getFactors().isEmpty());
        assertEquals(new BigDecimal("0.0500"), assessment.getScore());
        assertNotNull(assessment.getTimestamp());
    }

    @Test
    @DisplayName("Given transaction exceeding 2x historical average and high velocity, When evaluated, Then return elevated MEDIUM risk")
    void testEvaluateTransactionRisk_ElevatedVolumeAndVelocity() {
        TransactionRiskRequest request = TransactionRiskRequest.builder()
                .userId(102L)
                .amount(new BigDecimal("2500.00"))
                .currency("USDT")
                .velocityPerHour(12)
                .isNewRecipient(false)
                .userHistoricalAverage(new BigDecimal("1000.00"))
                .build();

        RiskAssessment assessment = riskService.evaluateTransactionRisk(request);

        assertNotNull(assessment);
        assertEquals(RiskLevel.MEDIUM, assessment.getLevel());
        assertEquals(RiskRecommendation.REQUIRE_2FA, assessment.getRecommendation());
        assertTrue(assessment.getFactors().contains("VOLUME_2X_HISTORICAL_ELEVATED"));
        assertTrue(assessment.getFactors().contains("HIGH_TRANSACTION_VELOCITY"));
    }

    @Test
    @DisplayName("Given transaction exceeding 5x historical volume, extreme velocity, and new recipient, When evaluated, Then return CRITICAL risk and REJECT_AND_FREEZE")
    void testEvaluateTransactionRisk_CriticalRisk() {
        TransactionRiskRequest request = TransactionRiskRequest.builder()
                .userId(103L)
                .amount(new BigDecimal("75000.00"))
                .currency("USDT")
                .velocityPerHour(25)
                .isNewRecipient(true)
                .userHistoricalAverage(new BigDecimal("5000.00"))
                .build();

        RiskAssessment assessment = riskService.evaluateTransactionRisk(request);

        assertNotNull(assessment);
        assertEquals(RiskLevel.CRITICAL, assessment.getLevel());
        assertEquals(RiskRecommendation.REJECT_AND_FREEZE, assessment.getRecommendation());
        assertTrue(assessment.getFactors().contains("VOLUME_5X_HISTORICAL_ANOMALY"));
        assertTrue(assessment.getFactors().contains("EXTREME_TRANSACTION_VELOCITY"));
        assertTrue(assessment.getFactors().contains("NEW_OR_UNVERIFIED_COUNTERPARTY"));
        assertTrue(assessment.getScore().compareTo(new BigDecimal("0.8500")) >= 0);
    }

    @Test
    @DisplayName("Given transaction with no historical average but large amount over $50k, When evaluated, Then include LARGE_TRANSACTION_VALUE factor")
    void testEvaluateTransactionRisk_LargeValueNoHistory() {
        TransactionRiskRequest request = TransactionRiskRequest.builder()
                .userId(104L)
                .amount(new BigDecimal("60000.00"))
                .currency("USDT")
                .isNewRecipient(false)
                .build();

        RiskAssessment assessment = riskService.evaluateTransactionRisk(request);

        assertNotNull(assessment);
        assertTrue(assessment.getFactors().contains("LARGE_TRANSACTION_VALUE"));
    }

    @Test
    @DisplayName("Given invalid transaction request parameters, When evaluated, Then throw IllegalArgumentException")
    void testEvaluateTransactionRisk_InvalidParameters() {
        assertThrows(IllegalArgumentException.class, () ->
                riskService.evaluateTransactionRisk(null));

        assertThrows(IllegalArgumentException.class, () ->
                riskService.evaluateTransactionRisk(TransactionRiskRequest.builder().userId(1L).amount(null).build()));

        assertThrows(IllegalArgumentException.class, () ->
                riskService.evaluateTransactionRisk(TransactionRiskRequest.builder().userId(1L).amount(BigDecimal.ZERO).build()));

        assertThrows(IllegalArgumentException.class, () ->
                riskService.evaluateTransactionRisk(TransactionRiskRequest.builder().userId(1L).amount(new BigDecimal("-10.00")).build()));
    }

    @Test
    @DisplayName("Given withdrawal request to recently whitelisted address under 24 hours, When evaluated, Then return elevated risk with 2FA")
    void testEvaluateWithdrawalRisk_RecentWhitelist() {
        WithdrawalRiskRequest request = WithdrawalRiskRequest.builder()
                .userId(201L)
                .amount(new BigDecimal("1000.00"))
                .currency("ETH")
                .destinationAddress("0x9999999999")
                .addressWhitelistedHours(6)
                .dailyLimit(new BigDecimal("50000.00"))
                .dailyWithdrawalTotal(new BigDecimal("2000.00"))
                .build();

        RiskAssessment assessment = riskService.evaluateWithdrawalRisk(request);

        assertNotNull(assessment);
        assertTrue(assessment.getFactors().contains("RECENTLY_WHITELISTED_ADDRESS_UNDER_24H"));
        assertEquals(RiskLevel.MEDIUM, assessment.getLevel());
        assertEquals(RiskRecommendation.REQUIRE_2FA, assessment.getRecommendation());
    }

    @Test
    @DisplayName("Given withdrawal request exceeding 24h limit, When evaluated, Then flag EXCEEDS_24H_WITHDRAWAL_LIMIT and require manual review")
    void testEvaluateWithdrawalRisk_ExceedsLimit() {
        WithdrawalRiskRequest request = WithdrawalRiskRequest.builder()
                .userId(202L)
                .amount(new BigDecimal("15000.00"))
                .currency("USDT")
                .destinationAddress("0x8888888888")
                .addressWhitelistedHours(72)
                .dailyLimit(new BigDecimal("20000.00"))
                .dailyWithdrawalTotal(new BigDecimal("10000.00"))
                .build();

        RiskAssessment assessment = riskService.evaluateWithdrawalRisk(request);

        assertNotNull(assessment);
        assertTrue(assessment.getFactors().contains("EXCEEDS_24H_WITHDRAWAL_LIMIT"));
        assertEquals(RiskLevel.HIGH, assessment.getLevel());
        assertEquals(RiskRecommendation.MANUAL_REVIEW, assessment.getRecommendation());
    }

    @Test
    @DisplayName("Given withdrawal request approaching 80% limit, When evaluated, Then flag APPROACHING_24H_WITHDRAWAL_LIMIT")
    void testEvaluateWithdrawalRisk_ApproachingLimit() {
        WithdrawalRiskRequest request = WithdrawalRiskRequest.builder()
                .userId(203L)
                .amount(new BigDecimal("7000.00"))
                .currency("USDT")
                .destinationAddress("0x7777777777")
                .addressWhitelistedHours(48)
                .dailyLimit(new BigDecimal("10000.00"))
                .dailyWithdrawalTotal(new BigDecimal("2000.00"))
                .build();

        RiskAssessment assessment = riskService.evaluateWithdrawalRisk(request);

        assertNotNull(assessment);
        assertTrue(assessment.getFactors().contains("APPROACHING_24H_WITHDRAWAL_LIMIT"));
    }

    @Test
    @DisplayName("Given invalid withdrawal request arguments, When evaluated, Then throw IllegalArgumentException")
    void testEvaluateWithdrawalRisk_InvalidArgs() {
        assertThrows(IllegalArgumentException.class, () ->
                riskService.evaluateWithdrawalRisk(null));

        assertThrows(IllegalArgumentException.class, () ->
                riskService.evaluateWithdrawalRisk(WithdrawalRiskRequest.builder().userId(1L).amount(null).build()));

        assertThrows(IllegalArgumentException.class, () ->
                riskService.evaluateWithdrawalRisk(WithdrawalRiskRequest.builder().userId(1L).amount(BigDecimal.ZERO).build()));
    }

    @Test
    @DisplayName("Given zero debt margin account, When evaluated, Then return HEALTHY and infinite health factor")
    void testEvaluateMarginHealth_NoDebt() {
        MarginEvaluationRequest request = MarginEvaluationRequest.builder()
                .userId(301L)
                .portfolioEquity(new BigDecimal("50000.00"))
                .borrowedAmount(BigDecimal.ZERO)
                .maintenanceMarginRequirement(new BigDecimal("0.15"))
                .build();

        MarginHealthReport report = riskService.evaluateMarginHealth(request);

        assertNotNull(report);
        assertEquals(MarginHealthReport.MarginStatus.HEALTHY, report.getStatus());
        assertFalse(report.isLiquidationRequired());
        assertEquals(new BigDecimal("999.99"), report.getHealthFactor());
    }

    @Test
    @DisplayName("Given healthy leveraged margin account, When evaluated, Then return HEALTHY status")
    void testEvaluateMarginHealth_Healthy() {
        MarginEvaluationRequest request = MarginEvaluationRequest.builder()
                .userId(302L)
                .portfolioEquity(new BigDecimal("100000.00"))
                .borrowedAmount(new BigDecimal("40000.00"))
                .maintenanceMarginRequirement(new BigDecimal("0.15"))
                .build();

        MarginHealthReport report = riskService.evaluateMarginHealth(request);

        assertNotNull(report);
        assertEquals(MarginHealthReport.MarginStatus.HEALTHY, report.getStatus());
        assertFalse(report.isLiquidationRequired());
        assertTrue(report.getHealthFactor().compareTo(new BigDecimal("1.40")) >= 0);
    }

    @Test
    @DisplayName("Given moderate margin account, When evaluated, Then return MODERATE status")
    void testEvaluateMarginHealth_Moderate() {
        MarginEvaluationRequest request = MarginEvaluationRequest.builder()
                .userId(303L)
                .portfolioEquity(new BigDecimal("60000.00"))
                .borrowedAmount(new BigDecimal("45000.00"))
                .maintenanceMarginRequirement(new BigDecimal("0.15"))
                .build();

        MarginHealthReport report = riskService.evaluateMarginHealth(request);

        assertNotNull(report);
        assertEquals(MarginHealthReport.MarginStatus.MODERATE, report.getStatus());
        assertFalse(report.isLiquidationRequired());
    }

    @Test
    @DisplayName("Given margin account in warning call territory, When evaluated, Then return WARNING_CALL status")
    void testEvaluateMarginHealth_WarningCall() {
        MarginEvaluationRequest request = MarginEvaluationRequest.builder()
                .userId(304L)
                .portfolioEquity(new BigDecimal("56000.00"))
                .borrowedAmount(new BigDecimal("48000.00"))
                .maintenanceMarginRequirement(new BigDecimal("0.15"))
                .build();

        MarginHealthReport report = riskService.evaluateMarginHealth(request);

        assertNotNull(report);
        assertEquals(MarginHealthReport.MarginStatus.WARNING_CALL, report.getStatus());
        assertFalse(report.isLiquidationRequired());
    }

    @Test
    @DisplayName("Given margin account with critical collateral deficit, When evaluated, Then trigger LIQUIDATION_REQUIRED")
    void testEvaluateMarginHealth_LiquidationRequired() {
        MarginEvaluationRequest request = MarginEvaluationRequest.builder()
                .userId(305L)
                .portfolioEquity(new BigDecimal("48000.00"))
                .borrowedAmount(new BigDecimal("50000.00"))
                .maintenanceMarginRequirement(new BigDecimal("0.15"))
                .build();

        MarginHealthReport report = riskService.evaluateMarginHealth(request);

        assertNotNull(report);
        assertEquals(MarginHealthReport.MarginStatus.LIQUIDATION_REQUIRED, report.getStatus());
        assertTrue(report.isLiquidationRequired());
    }

    @Test
    @DisplayName("Given invalid margin evaluation arguments, When evaluated, Then throw IllegalArgumentException")
    void testEvaluateMarginHealth_InvalidArgs() {
        assertThrows(IllegalArgumentException.class, () ->
                riskService.evaluateMarginHealth(null));

        assertThrows(IllegalArgumentException.class, () ->
                riskService.evaluateMarginHealth(MarginEvaluationRequest.builder().userId(1L).portfolioEquity(null).build()));

        assertThrows(IllegalArgumentException.class, () ->
                riskService.evaluateMarginHealth(MarginEvaluationRequest.builder().userId(1L).portfolioEquity(new BigDecimal("-1.00")).build()));
    }

    @Test
    @DisplayName("Given legacy void risk methods, When invoked, Then complete successfully without error")
    void testLegacyVoidMethods() {
        assertDoesNotThrow(riskService::calculateLoginRisk);
        assertDoesNotThrow(riskService::calculateTransactionRisk);
        assertDoesNotThrow(riskService::calculateWithdrawalRisk);
    }
}
