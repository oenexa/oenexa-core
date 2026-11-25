package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.compliance.dto.AmlEvaluationRequest;
import org.oenexa.compliance.entity.AmlTransactionSnapshotEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AmlPatternDetectionEngineTest {

    private AmlPatternDetectionEngine engine;

    @BeforeEach
    void setUp() {
        engine = new AmlPatternDetectionEngine();
    }

    @Test
    @DisplayName("Given standard clean transaction with benign history, When evaluated, Then clean result is returned")
    void testStandardCleanTransaction() {
        LocalDateTime now = LocalDateTime.now();
        AmlTransactionSnapshotEntity pastTx = new AmlTransactionSnapshotEntity();
        pastTx.setAmount(new BigDecimal("50.00"));
        pastTx.setTransactionType("CARD_PAYMENT");
        pastTx.setTransactionTimestamp(now.minusDays(10));
        pastTx.setCounterpartyId("OTHER-MERCHANT");

        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-clean", "tx-clean", new BigDecimal("500.00"), "USD", "USA", false, false,
                null, "TRADE", null, null, now
        );
        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of(pastTx));
        assertThat(result.detected()).isFalse();
        assertThat(result.severity()).isEqualTo("LOW");
        assertThat(result.riskScore()).isEqualTo(10);
    }

    @Test
    @DisplayName("Given outbound withdrawal with small past deposit (<80%), When evaluated, Then layering is NOT triggered")
    void testOutboundWithoutLayering() {
        LocalDateTime now = LocalDateTime.now();
        AmlTransactionSnapshotEntity deposit = new AmlTransactionSnapshotEntity();
        deposit.setAmount(new BigDecimal("10000.00"));
        deposit.setTransactionType("DEPOSIT");
        deposit.setTransactionTimestamp(now.minusMinutes(10));

        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-small-out", "tx-small-out", new BigDecimal("200.00"), "USD", "USA", false, false,
                null, "WITHDRAWAL", "acc-1", "acc-2", now
        );

        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of(deposit));
        assertThat(result.detected()).isFalse();
    }

    @Test
    @DisplayName("Given active account with recent activity, When evaluating dormant rule, Then dormant spike is NOT triggered")
    void testActiveAccountNotDormant() {
        LocalDateTime now = LocalDateTime.now();
        AmlTransactionSnapshotEntity recentTx = new AmlTransactionSnapshotEntity();
        recentTx.setAmount(new BigDecimal("100.00"));
        recentTx.setTransactionTimestamp(now.minusDays(5));

        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-active", "tx-act", new BigDecimal("6000.00"), "USD", "USA", false, false,
                null, "TRANSFER", "acc-1", "acc-2", now
        );

        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of(recentTx));
        assertThat(result.detected()).isFalse();
    }

    @Test
    @DisplayName("Given null counterparty jurisdiction, When evaluated, Then high-risk jurisdiction check is skipped")
    void testNullCounterpartyJurisdiction() {
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-null-jur", "tx-nj", new BigDecimal("500.00"), "USD", null, false, false
        );
        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of());
        assertThat(result.detected()).isFalse();
    }

    @Test
    @DisplayName("Given amount above $10,000 threshold, When evaluated, Then structuring is NOT triggered")
    void testAmountAboveStructuringThreshold() {
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-above-10k", "tx-15k", new BigDecimal("15000.00"), "USD", "USA", false, false
        );
        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of());
        assertThat(result.detected()).isFalse();
    }

    @Test
    @DisplayName("Given null history list, When evaluated, Then clean result is returned without NPE")
    void testNullHistory() {
        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-null-hist", "tx-nh", new BigDecimal("500.00"), "USD", "USA", false, false
        );
        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, null);
        assertThat(result.detected()).isFalse();
    }

    @Test
    @DisplayName("Given multi-transaction below $10,000 threshold, When evaluated, Then smurfing is NOT triggered")
    void testMultiTransactionBelowThreshold() {
        LocalDateTime now = LocalDateTime.now();
        AmlTransactionSnapshotEntity snap = new AmlTransactionSnapshotEntity();
        snap.setAmount(new BigDecimal("3000.00"));
        snap.setTransactionTimestamp(now.minusHours(10));

        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-sub-smurf", "tx-sub", new BigDecimal("2000.00"), "USD", "USA", false, false,
                "cp-1", "TRANSFER", "acc-1", "acc-2", now
        );

        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of(snap));
        assertThat(result.detected()).isFalse();
    }

    @Test
    @DisplayName("Given null transaction type, When evaluated, Then default TRANSFER is applied without triggering layering")
    void testNullTransactionType() {
        LocalDateTime now = LocalDateTime.now();
        AmlTransactionSnapshotEntity snap = new AmlTransactionSnapshotEntity();
        snap.setAmount(new BigDecimal("100.00"));
        snap.setTransactionType("CARD_PAYMENT");
        snap.setTransactionTimestamp(now.minusDays(5));

        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-null-type", "tx-nt", new BigDecimal("500.00"), "USD", "USA", false, false,
                null, null, "acc-1", "acc-2", now
        );

        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of(snap));
        assertThat(result.detected()).isFalse();
    }

    @Test
    @DisplayName("Given inbound deposit followed by rapid withdrawal, When evaluated, Then LAYERING is triggered")
    void testLayeringInbound() {
        LocalDateTime now = LocalDateTime.now();
        AmlTransactionSnapshotEntity inbound = new AmlTransactionSnapshotEntity();
        inbound.setAmount(new BigDecimal("10000.00"));
        inbound.setTransactionType("INBOUND");
        inbound.setTransactionTimestamp(now.minusMinutes(10));

        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-inbound", "tx-out", new BigDecimal("8500.00"), "USD", "USA", false, false,
                "cp-ext", "WITHDRAWAL", "acc-1", "acc-ext", now
        );

        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of(inbound));
        assertThat(result.detected()).isTrue();
        assertThat(result.patternType()).isEqualTo(AmlPatternType.LAYERING);
    }

    @Test
    @DisplayName("Given non-deposit transaction within 30m, When evaluating layering, Then layering is NOT triggered")
    void testRapidFlowNonDeposit() {
        LocalDateTime now = LocalDateTime.now();
        AmlTransactionSnapshotEntity nonDeposit = new AmlTransactionSnapshotEntity();
        nonDeposit.setAmount(new BigDecimal("10000.00"));
        nonDeposit.setTransactionType("PAYMENT");
        nonDeposit.setTransactionTimestamp(now.minusMinutes(10));

        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-non-dep", "tx-out", new BigDecimal("8500.00"), "USD", "USA", false, false,
                "cp-ext", "WITHDRAWAL", "acc-1", "acc-ext", now
        );

        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of(nonDeposit));
        assertThat(result.detected()).isFalse();
    }

    @Test
    @DisplayName("Given account with both historical (>180d) and recent (<180d) activity, When evaluated, Then DORMANT_SPIKE is NOT triggered")
    void testAccountWithPastAndRecentActivity() {
        LocalDateTime now = LocalDateTime.now();
        AmlTransactionSnapshotEntity oldTx = new AmlTransactionSnapshotEntity();
        oldTx.setAmount(new BigDecimal("100.00"));
        oldTx.setTransactionTimestamp(now.minusDays(200));

        AmlTransactionSnapshotEntity recentTx = new AmlTransactionSnapshotEntity();
        recentTx.setAmount(new BigDecimal("100.00"));
        recentTx.setTransactionTimestamp(now.minusDays(10));

        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-active-dorm", "tx-act-d", new BigDecimal("6000.00"), "USD", "USA", false, false,
                "cp-y", "TRANSFER", "acc-1", "acc-y", now
        );

        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of(oldTx, recentTx));
        assertThat(result.detected()).isFalse();
    }

    @Test
    @DisplayName("Given past transaction with different counterparty within 24h, When evaluated, Then CIRCULAR_FLOW is NOT triggered")
    void testDifferentCounterpartyNotCircular() {
        LocalDateTime now = LocalDateTime.now();
        AmlTransactionSnapshotEntity pastTx = new AmlTransactionSnapshotEntity();
        pastTx.setAmount(new BigDecimal("100.00"));
        pastTx.setCounterpartyId("OTHER-PARTNER");
        pastTx.setTransactionTimestamp(now.minusHours(5));

        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-circle-diff", "tx-cd", new BigDecimal("500.00"), "USD", "USA", false, false,
                "PARTNER-X", "TRANSFER", "acc-1", "acc-x", now
        );

        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of(pastTx));
        assertThat(result.detected()).isFalse();
    }

    @Test
    @DisplayName("Given past transaction with null counterparty within 24h, When evaluated, Then CIRCULAR_FLOW is NOT triggered")
    void testNullPastCounterpartyNotCircular() {
        LocalDateTime now = LocalDateTime.now();
        AmlTransactionSnapshotEntity pastTx = new AmlTransactionSnapshotEntity();
        pastTx.setAmount(new BigDecimal("100.00"));
        pastTx.setCounterpartyId(null);
        pastTx.setTransactionTimestamp(now.minusHours(5));

        AmlEvaluationRequest request = new AmlEvaluationRequest(
                "cust-circle-null", "tx-cn", new BigDecimal("500.00"), "USD", "USA", false, false,
                "PARTNER-X", "TRANSFER", "acc-1", "acc-x", now
        );

        AmlPatternDetectionEngine.DetectionResult result = engine.evaluate(request, List.of(pastTx));
        assertThat(result.detected()).isFalse();
    }
}
