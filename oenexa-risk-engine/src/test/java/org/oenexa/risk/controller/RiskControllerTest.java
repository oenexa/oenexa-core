package org.oenexa.risk.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.risk.dto.MarginEvaluationRequest;
import org.oenexa.risk.dto.RiskMetricsResponse;
import org.oenexa.risk.dto.TransactionRiskRequest;
import org.oenexa.risk.dto.WithdrawalRiskRequest;
import org.oenexa.risk.kafka.consumer.RiskEventConsumer;
import org.oenexa.risk.model.MarginHealthReport;
import org.oenexa.risk.model.RiskAssessment;
import org.oenexa.risk.service.RiskScoringService;
import org.oenexa.risk.service.impl.RiskScoringServiceImpl;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("RiskController Test Suite - Zero Mockito")
class RiskControllerTest {

    private RiskController controller;
    private RiskEventConsumer consumer;

    @BeforeEach
    void setUp() {
        RiskScoringService riskService = new RiskScoringServiceImpl();
        consumer = new RiskEventConsumer(riskService);
        controller = new RiskController(riskService, consumer);
    }

    @Test
    @DisplayName("Given TransactionRiskRequest, When evaluateTransaction is called, Then return 200 OK with RiskAssessment")
    void testEvaluateTransaction() {
        TransactionRiskRequest request = TransactionRiskRequest.builder()
                .userId(1L)
                .amount(new BigDecimal("500.00"))
                .currency("USDT")
                .velocityPerHour(3)
                .isNewRecipient(false)
                .build();

        ResponseEntity<ApiResponse<RiskAssessment>> response = controller.evaluateTransaction(request);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Transaction risk evaluated", response.getBody().getMessage());
        assertNotNull(response.getBody().getData());
    }

    @Test
    @DisplayName("Given WithdrawalRiskRequest, When evaluateWithdrawal is called, Then return 200 OK with RiskAssessment")
    void testEvaluateWithdrawal() {
        WithdrawalRiskRequest request = WithdrawalRiskRequest.builder()
                .userId(2L)
                .amount(new BigDecimal("1000.00"))
                .currency("USDT")
                .destinationAddress("0x1234567890")
                .addressWhitelistedHours(48)
                .dailyLimit(new BigDecimal("10000.00"))
                .dailyWithdrawalTotal(new BigDecimal("1000.00"))
                .build();

        ResponseEntity<ApiResponse<RiskAssessment>> response = controller.evaluateWithdrawal(request);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Withdrawal risk evaluated", response.getBody().getMessage());
        assertNotNull(response.getBody().getData());
    }

    @Test
    @DisplayName("Given MarginEvaluationRequest, When evaluateMargin is called, Then return 200 OK with MarginHealthReport")
    void testEvaluateMargin() {
        MarginEvaluationRequest request = MarginEvaluationRequest.builder()
                .userId(3L)
                .portfolioEquity(new BigDecimal("100000.00"))
                .borrowedAmount(new BigDecimal("20000.00"))
                .maintenanceMarginRequirement(new BigDecimal("0.15"))
                .build();

        ResponseEntity<ApiResponse<MarginHealthReport>> response = controller.evaluateMargin(request);

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Margin health evaluated", response.getBody().getMessage());
        assertNotNull(response.getBody().getData());
        assertFalse(response.getBody().getData().isLiquidationRequired());
    }

    @Test
    @DisplayName("Given processed risk events, When getMetrics is called, Then return real-time metrics response")
    void testGetMetrics() {
        // First process a transaction
        controller.evaluateTransaction(TransactionRiskRequest.builder()
                .userId(4L)
                .amount(new BigDecimal("200.00"))
                .currency("USDT")
                .build());

        ResponseEntity<ApiResponse<RiskMetricsResponse>> response = controller.getMetrics();

        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());

        RiskMetricsResponse data = response.getBody().getData();
        assertNotNull(data);
        assertEquals("ONLINE_ACTIVE", data.getEngineStatus());
        assertEquals(1, data.getTotalEventsProcessed());
        assertNotEquals("NONE", data.getLastAssessmentId());
    }
}
