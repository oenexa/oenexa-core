package org.oenexa.risk.kafka.consumer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.risk.dto.MarginEvaluationRequest;
import org.oenexa.risk.dto.TransactionRiskRequest;
import org.oenexa.risk.dto.WithdrawalRiskRequest;
import org.oenexa.risk.model.MarginHealthReport;
import org.oenexa.risk.model.RiskAssessment;
import org.oenexa.risk.model.RiskLevel;
import org.oenexa.risk.service.RiskScoringService;
import org.oenexa.risk.service.impl.RiskScoringServiceImpl;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RiskEventConsumer Test Suite - Zero Mockito")
class RiskEventConsumerTest {

    private RiskEventConsumer consumer;
    private RiskScoringService riskService;

    @BeforeEach
    void setUp() {
        riskService = new RiskScoringServiceImpl();
        consumer = new RiskEventConsumer(riskService);
    }

    @Test
    @DisplayName("Given low-risk transaction event, When processed, Then increment processed count and record assessment")
    void testProcessTransactionEvent_LowRisk() {
        TransactionRiskRequest request = TransactionRiskRequest.builder()
                .userId(1L)
                .amount(new BigDecimal("100.00"))
                .currency("USDT")
                .velocityPerHour(1)
                .isNewRecipient(false)
                .build();

        RiskAssessment assessment = consumer.processTransactionEvent(request);

        assertNotNull(assessment);
        assertEquals(RiskLevel.LOW, assessment.getLevel());
        assertEquals(1, consumer.getProcessedEventCount());
        assertEquals(0, consumer.getHighRiskAlertCount());
        assertEquals(assessment, consumer.getLastProcessedAssessment());
    }

    @Test
    @DisplayName("Given critical transaction event, When processed, Then increment both processed count and high risk alert count")
    void testProcessTransactionEvent_Critical() {
        TransactionRiskRequest request = TransactionRiskRequest.builder()
                .userId(2L)
                .amount(new BigDecimal("100000.00"))
                .currency("USDT")
                .velocityPerHour(30)
                .isNewRecipient(true)
                .userHistoricalAverage(new BigDecimal("1000.00"))
                .build();

        RiskAssessment assessment = consumer.processTransactionEvent(request);

        assertNotNull(assessment);
        assertEquals(RiskLevel.CRITICAL, assessment.getLevel());
        assertEquals(1, consumer.getProcessedEventCount());
        assertEquals(1, consumer.getHighRiskAlertCount());
    }

    @Test
    @DisplayName("Given withdrawal event exceeding daily limits, When processed, Then record high risk alert")
    void testProcessWithdrawalEvent_HighRisk() {
        WithdrawalRiskRequest request = WithdrawalRiskRequest.builder()
                .userId(3L)
                .amount(new BigDecimal("50000.00"))
                .currency("USDT")
                .destinationAddress("0xdeadbeef")
                .dailyLimit(new BigDecimal("20000.00"))
                .dailyWithdrawalTotal(new BigDecimal("10000.00"))
                .build();

        RiskAssessment assessment = consumer.processWithdrawalEvent(request);

        assertNotNull(assessment);
        assertEquals(RiskLevel.HIGH, assessment.getLevel());
        assertEquals(1, consumer.getProcessedEventCount());
        assertEquals(1, consumer.getHighRiskAlertCount());
    }

    @Test
    @DisplayName("Given margin event requiring liquidation, When processed, Then trigger liquidation alert count")
    void testProcessMarginEvent_Liquidation() {
        MarginEvaluationRequest request = MarginEvaluationRequest.builder()
                .userId(4L)
                .portfolioEquity(new BigDecimal("20000.00"))
                .borrowedAmount(new BigDecimal("25000.00"))
                .maintenanceMarginRequirement(new BigDecimal("0.15"))
                .build();

        MarginHealthReport report = consumer.processMarginEvent(request);

        assertNotNull(report);
        assertTrue(report.isLiquidationRequired());
        assertEquals(1, consumer.getProcessedEventCount());
        assertEquals(1, consumer.getHighRiskAlertCount());
    }

    @Test
    @DisplayName("Given raw Kafka message with and without critical content, When onMessage is invoked, Then track processed and alerts accurately")
    void testRawPayloadProcessing() {
        consumer.onMessage("ORDER_PLACED:BTCUSDT:AMOUNT_1.5");
        assertEquals(1, consumer.getProcessedEventCount());
        assertEquals(0, consumer.getHighRiskAlertCount());

        consumer.onMessage("ALERT:CRITICAL_VOLUME_ANOMALY_DETECTED");
        assertEquals(2, consumer.getProcessedEventCount());
        assertEquals(1, consumer.getHighRiskAlertCount());
    }
}
