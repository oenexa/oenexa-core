package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.FraudType;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationRequest;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationResponse;
import org.oenexa.compliance.dto.FraudAction;
import org.oenexa.compliance.dto.FraudRiskTier;
import org.oenexa.compliance.dto.FraudVector;
import org.oenexa.compliance.dto.TransactionFraudEvaluationRequest;
import org.oenexa.compliance.dto.TransactionFraudEvaluationResponse;
import org.oenexa.compliance.service.fake.ComplianceTestSecretHelper;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FraudEvaluationEngineTest {

    private FraudEvaluationEngine engine;

    @BeforeEach
    void setUp() {
        ComplianceTestSecretHelper.ensureTestSecret();
        engine = new FraudEvaluationEngine();
    }

    @Test
    @DisplayName("Given clean transaction, When evaluateTransaction called, Then score is 50, tier LOW, action ALLOW")
    void testEvaluateTransaction_Clean() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-clean", "tx-1", new BigDecimal("100.0"), "USD", "PAYMENT", "1.1.1.1", "fp-1", "US", "US"
        );

        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);

        assertThat(resp.fraudScore()).isEqualTo(50);
        assertThat(resp.riskTier()).isEqualTo(FraudRiskTier.LOW);
        assertThat(resp.action()).isEqualTo(FraudAction.ALLOW);
        assertThat(resp.primaryFraudType()).isEqualTo(FraudType.TRANSACTION_FRAUD);
        assertThat(resp.flaggedSignals()).isEmpty();
        assertThat(resp.signalBreakdown()).isEmpty();
        assertThat(resp.auditSignature()).isNotBlank();
        assertThat(resp.evaluatedAt()).isNotNull();
    }

    @Test
    @DisplayName("Given withdrawal post password reset and MFA change, When evaluateTransaction called, Then ATO score and signals added")
    void testEvaluateTransaction_AtoPostPasswordResetAndMfa() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-ato", "tx-2", new BigDecimal("500.0"), "USD", "WITHDRAWAL", "2.2.2.2", "fp-2", "US", "US",
                0, 7200, 1800, BigDecimal.ZERO, BigDecimal.ZERO, false, false
        );

        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);

        assertThat(resp.fraudScore()).isEqualTo(700);
        assertThat(resp.riskTier()).isEqualTo(FraudRiskTier.HIGH);
        assertThat(resp.action()).isEqualTo(FraudAction.MANUAL_REVIEW);
        assertThat(resp.primaryFraudType()).isEqualTo(FraudType.ACCOUNT_TAKEOVER);
        assertThat(resp.flaggedSignals()).contains("RAPID_WITHDRAWAL_POST_PASSWORD_RESET", "WITHDRAWAL_POST_MFA_MODIFICATION");
        assertThat(resp.signalBreakdown()).containsEntry("ACCOUNT_TAKEOVER", 650);
    }

    @Test
    @DisplayName("Given transfer post password reset, When evaluateTransaction called, Then TRANSFER is treated as high-risk channel")
    void testEvaluateTransaction_TransferChannel() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-transfer", "tx-2b", new BigDecimal("500.0"), "USD", "TRANSFER", "2.2.2.2", "fp-2", "US", "US",
                0, -1, 1800, BigDecimal.ZERO, BigDecimal.ZERO, false, false
        );

        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);
        assertThat(resp.fraudScore()).isEqualTo(400);
        assertThat(resp.flaggedSignals()).contains("RAPID_WITHDRAWAL_POST_PASSWORD_RESET");
    }

    @Test
    @DisplayName("Given expired or negative password/MFA intervals, When evaluateTransaction called, Then no ATO signals")
    void testEvaluateTransaction_ExpiredPasswordMfaIntervals() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-expired", "tx-2c", new BigDecimal("500.0"), "USD", "WITHDRAWAL", "2.2.2.2", "fp-2", "US", "US",
                0, 100000, 5000, BigDecimal.ZERO, BigDecimal.ZERO, false, false
        );

        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);
        assertThat(resp.fraudScore()).isEqualTo(50);
        assertThat(resp.flaggedSignals()).doesNotContain("RAPID_WITHDRAWAL_POST_PASSWORD_RESET");
    }

    @Test
    @DisplayName("Given carding velocity with 5+ failed attempts and BIN geo mismatch, When evaluateTransaction called, Then carding score added")
    void testEvaluateTransaction_CardingVelocity5Attempts() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-card", "tx-3", new BigDecimal("200.0"), "USD", "CARD_CHARGE", "3.3.3.3", "fp-3", "GB", "US",
                5, -1, -1, BigDecimal.ZERO, BigDecimal.ZERO, false, false
        );

        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);

        assertThat(resp.fraudScore()).isEqualTo(550);
        assertThat(resp.riskTier()).isEqualTo(FraudRiskTier.MEDIUM);
        assertThat(resp.action()).isEqualTo(FraudAction.STEP_UP_CHALLENGE);
        assertThat(resp.primaryFraudType()).isEqualTo(FraudType.TRANSACTION_FRAUD);
        assertThat(resp.flaggedSignals()).contains("EXCESSIVE_FAILED_CHARGE_ATTEMPTS", "CARD_BIN_GEO_MISMATCH");
        assertThat(resp.signalBreakdown()).containsEntry("CARDING_VELOCITY", 500);
    }

    @Test
    @DisplayName("Given carding velocity with 3 failed attempts and matching BIN geo, When evaluateTransaction called, Then moderate carding score")
    void testEvaluateTransaction_CardingVelocity3Attempts() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-card3", "tx-3b", new BigDecimal("200.0"), "USD", "CARD_CHARGE", "3.3.3.3", "fp-3", "US", "US",
                3, -1, -1, BigDecimal.ZERO, BigDecimal.ZERO, false, false
        );

        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);
        assertThat(resp.fraudScore()).isEqualTo(300);
        assertThat(resp.flaggedSignals()).contains("SUSPICIOUS_CARD_ATTEMPT_VELOCITY");
    }

    @Test
    @DisplayName("Given blank or null BIN/User countries, When evaluateTransaction called, Then geo mismatch ignored")
    void testEvaluateTransaction_BlankCardBinOrUserCountry() {
        TransactionFraudEvaluationRequest req1 = new TransactionFraudEvaluationRequest(
                "c-bin1", "tx-3c", new BigDecimal("200.0"), "USD", "CARD_CHARGE", "3.3.3.3", "fp-3", null, "US",
                1, -1, -1, BigDecimal.ZERO, BigDecimal.ZERO, false, false
        );
        assertThat(engine.evaluateTransaction(req1).fraudScore()).isEqualTo(50);

        TransactionFraudEvaluationRequest req2 = new TransactionFraudEvaluationRequest(
                "c-bin2", "tx-3d", new BigDecimal("200.0"), "USD", "CARD_CHARGE", "3.3.3.3", "fp-3", "US", "",
                1, -1, -1, BigDecimal.ZERO, BigDecimal.ZERO, false, false
        );
        assertThat(engine.evaluateTransaction(req2).fraudScore()).isEqualTo(50);
    }

    @Test
    @DisplayName("Given transaction 500% above 30d baseline and 1h surge, When evaluateTransaction called, Then anomaly score added")
    void testEvaluateTransaction_VolumeAnomaly() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-vol", "tx-4", new BigDecimal("6000.0"), "USD", "PURCHASE", "4.4.4.4", "fp-4", "US", "US",
                0, -1, -1, new BigDecimal("4000.0"), new BigDecimal("1000.0"), false, false
        );

        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);

        assertThat(resp.fraudScore()).isEqualTo(500);
        assertThat(resp.primaryFraudType()).isEqualTo(FraudType.TRANSACTION_FRAUD);
        assertThat(resp.flaggedSignals()).contains("TRANSACTION_AMOUNT_500PCT_ABOVE_HISTORICAL_AVERAGE", "ROLLING_1H_VOLUME_SURGE");
        assertThat(resp.signalBreakdown()).containsEntry("TRANSACTIONAL_ANOMALY", 450);
    }

    @Test
    @DisplayName("Given null volume metrics, When evaluateTransaction called, Then null-safe defaults prevent errors")
    void testEvaluateTransaction_NullMonetaryVolumes() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-null-vol", "tx-null-vol", null, "USD", "PURCHASE", "4.4.4.4", "fp-4", "US", "US",
                0, -1, -1, null, null, false, false
        );
        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);
        assertThat(resp.fraudScore()).isEqualTo(50);
    }

    @Test
    @DisplayName("Given Tor/VPN and emulator threats, When evaluateTransaction called, Then device score added")
    void testEvaluateTransaction_DeviceThreats() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-dev", "tx-5", new BigDecimal("100.0"), "USD", "PURCHASE", "5.5.5.5", "fp-5", "US", "US",
                0, -1, -1, BigDecimal.ZERO, BigDecimal.ZERO, true, true
        );

        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);

        assertThat(resp.fraudScore()).isEqualTo(400);
        assertThat(resp.flaggedSignals()).contains("ANONYMIZED_IP_TOR_OR_VPN", "UNTRUSTED_DEVICE_EMULATOR_OR_ROOTED");
        assertThat(resp.signalBreakdown()).containsEntry("DEVICE_THREAT", 350);
    }

    @Test
    @DisplayName("Given massive multi-vector fraud, When evaluateTransaction called, Then score capped at 1000 and FREEZE_IMMEDIATE")
    void testEvaluateTransaction_CriticalCap() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-max", "tx-max", new BigDecimal("100000.0"), "USD", "WITHDRAWAL", "6.6.6.6", "fp-6", "RU", "US",
                10, 60, 60, new BigDecimal("50000.0"), new BigDecimal("5000.0"), true, true
        );

        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);

        assertThat(resp.fraudScore()).isEqualTo(1000);
        assertThat(resp.riskTier()).isEqualTo(FraudRiskTier.CRITICAL);
        assertThat(resp.action()).isEqualTo(FraudAction.FREEZE_IMMEDIATE);
        assertThat(resp.primaryFraudType()).isEqualTo(FraudType.ACCOUNT_TAKEOVER);
    }

    @Test
    @DisplayName("Given null transactionType, When evaluateTransaction called, Then default type TRANSACTION used without error")
    void testEvaluateTransaction_NullTransactionType() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-null-type", "tx-null", new BigDecimal("100.0"), "USD", null, "1.1.1.1", "fp", "US", "US"
        );
        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);
        assertThat(resp.fraudScore()).isEqualTo(50);
    }

    @Test
    @DisplayName("Given clean ATO request, When evaluateAccountTakeover called, Then score is 50 and atoDetected is false")
    void testEvaluateAccountTakeover_Clean() {
        AccountTakeoverEvaluationRequest req = new AccountTakeoverEvaluationRequest(
                "c-ato-clean", "1.1.1.1", "fp-clean", false, false, "GENERAL"
        );

        AccountTakeoverEvaluationResponse resp = engine.evaluateAccountTakeover(req);

        assertThat(resp.atoScore()).isEqualTo(50);
        assertThat(resp.riskTier()).isEqualTo(FraudRiskTier.LOW);
        assertThat(resp.action()).isEqualTo(FraudAction.ALLOW);
        assertThat(resp.atoDetected()).isFalse();
        assertThat(resp.flaggedSignals()).isEmpty();
    }

    @Test
    @DisplayName("Given full ATO signals, When evaluateAccountTakeover called, Then score capped at 1000, atoDetected is true, FREEZE_IMMEDIATE")
    void testEvaluateAccountTakeover_FullAto() {
        AccountTakeoverEvaluationRequest req = new AccountTakeoverEvaluationRequest(
                "c-ato-full", "2.2.2.2", "fp-ato", true, true, 8, 4, 1200, 3600, "WITHDRAWAL"
        );

        AccountTakeoverEvaluationResponse resp = engine.evaluateAccountTakeover(req);

        assertThat(resp.atoScore()).isEqualTo(1000);
        assertThat(resp.riskTier()).isEqualTo(FraudRiskTier.CRITICAL);
        assertThat(resp.action()).isEqualTo(FraudAction.FREEZE_IMMEDIATE);
        assertThat(resp.atoDetected()).isTrue();
        assertThat(resp.flaggedSignals()).contains(
                "PASSWORD_RESET_WITHIN_1_HOUR",
                "MFA_RESET_WITHIN_24_HOURS",
                "SIMULTANEOUS_NEW_DEVICE_AND_NEW_IP",
                "HIGH_FAILED_LOGIN_VELOCITY",
                "CREDENTIAL_STUFFING_DISTRIBUTED_IPS",
                "HIGH_RISK_ACTION_ATTEMPTED_DURING_ATO_WINDOW"
        );
    }

    @Test
    @DisplayName("Given ATO with other high-risk actions (API_KEY_CREATE, PROFILE_UPDATE), When evaluateAccountTakeover called, Then action penalty added")
    void testEvaluateAccountTakeover_OtherHighRiskActions() {
        AccountTakeoverEvaluationRequest reqApi = new AccountTakeoverEvaluationRequest(
                "c-ato-api", "2.2.2.2", "fp-ato", true, true, 0, 0, 1200, -1, "API_KEY_CREATE"
        );
        AccountTakeoverEvaluationResponse respApi = engine.evaluateAccountTakeover(reqApi);
        assertThat(respApi.atoScore()).isEqualTo(750);
        assertThat(respApi.riskTier()).isEqualTo(FraudRiskTier.HIGH);
        assertThat(respApi.action()).isEqualTo(FraudAction.MANUAL_REVIEW);

        AccountTakeoverEvaluationRequest reqProfile = new AccountTakeoverEvaluationRequest(
                "c-ato-prof", "2.2.2.2", "fp-ato", true, true, 0, 0, 1200, -1, "PROFILE_UPDATE"
        );
        AccountTakeoverEvaluationResponse respProf = engine.evaluateAccountTakeover(reqProfile);
        assertThat(respProf.atoScore()).isEqualTo(750);

        AccountTakeoverEvaluationRequest reqNullAction = new AccountTakeoverEvaluationRequest(
                "c-ato-null", "2.2.2.2", "fp-ato", false, false, 0, 0, -1, -1, null
        );
        AccountTakeoverEvaluationResponse respNullAction = engine.evaluateAccountTakeover(reqNullAction);
        assertThat(respNullAction.atoScore()).isEqualTo(50);
    }

    @Test
    @DisplayName("Given recent password/MFA reset on normal payment, When evaluateTransaction called, Then no ATO signals")
    void testEvaluateTransaction_RecentPasswordReset_NormalPayment() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-norm", "tx-norm", new BigDecimal("100.0"), "USD", "PAYMENT", "1.1.1.1", "fp-norm", "US", "US",
                0, 3600, 1800, BigDecimal.ZERO, BigDecimal.ZERO, false, false
        );
        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);
        assertThat(resp.fraudScore()).isEqualTo(50);
        assertThat(resp.flaggedSignals()).isEmpty();
    }

    @Test
    @DisplayName("Given card bin country edge cases, When evaluateTransaction called, Then handled without exceptions")
    void testEvaluateTransaction_CardBinCountryEdgeCases() {
        TransactionFraudEvaluationRequest req1 = new TransactionFraudEvaluationRequest(
                "c-bin-null-user", "tx-b1", new BigDecimal("100.0"), "USD", "PAYMENT", "1.1.1.1", "fp", "US", null,
                0, -1, -1, BigDecimal.ZERO, BigDecimal.ZERO, false, false
        );
        assertThat(engine.evaluateTransaction(req1).fraudScore()).isEqualTo(50);

        TransactionFraudEvaluationRequest req2 = new TransactionFraudEvaluationRequest(
                "c-bin-blank", "tx-b2", new BigDecimal("100.0"), "USD", "PAYMENT", "1.1.1.1", "fp", "   ", "US",
                0, -1, -1, BigDecimal.ZERO, BigDecimal.ZERO, false, false
        );
        assertThat(engine.evaluateTransaction(req2).fraudScore()).isEqualTo(50);
    }

    @Test
    @DisplayName("Given transaction within 30d baseline volume, When evaluateTransaction called, Then no anomaly signals")
    void testEvaluateTransaction_NormalVolumeWithin30dBaseline() {
        TransactionFraudEvaluationRequest req = new TransactionFraudEvaluationRequest(
                "c-baseline", "tx-base", new BigDecimal("500.0"), "USD", "PAYMENT", "1.1.1.1", "fp", "US", "US",
                0, -1, -1, new BigDecimal("1000.0"), new BigDecimal("1000.0"), false, false
        );
        TransactionFraudEvaluationResponse resp = engine.evaluateTransaction(req);
        assertThat(resp.fraudScore()).isEqualTo(50);
        assertThat(resp.flaggedSignals()).doesNotContain("TRANSACTION_AMOUNT_500PCT_ABOVE_HISTORICAL_AVERAGE");
        assertThat(resp.flaggedSignals()).doesNotContain("ROLLING_1H_VOLUME_SURGE");
    }

    @Test
    @DisplayName("Given ATO evaluation with intervals above threshold, When evaluateAccountTakeover called, Then no reset signals")
    void testEvaluateAccountTakeover_IntervalsAboveThreshold() {
        AccountTakeoverEvaluationRequest req = new AccountTakeoverEvaluationRequest(
                "c-above", "1.1.1.1", "fp", false, false, 0, 0, 5000, 100000, "GENERAL"
        );
        AccountTakeoverEvaluationResponse resp = engine.evaluateAccountTakeover(req);
        assertThat(resp.atoScore()).isEqualTo(50);
        assertThat(resp.flaggedSignals()).isEmpty();
    }

    @Test
    @DisplayName("Given new device with known IP, When evaluateAccountTakeover called, Then simultaneous signal is not added")
    void testEvaluateAccountTakeover_NewDeviceOldIp() {
        AccountTakeoverEvaluationRequest req = new AccountTakeoverEvaluationRequest(
                "c-dev-only", "1.1.1.1", "fp", true, false, 0, 0, -1, -1, "GENERAL"
        );
        AccountTakeoverEvaluationResponse resp = engine.evaluateAccountTakeover(req);
        assertThat(resp.flaggedSignals()).doesNotContain("SIMULTANEOUS_NEW_DEVICE_AND_NEW_IP");
    }

    @Test
    @DisplayName("Given score >= 400 but action is GENERAL, When evaluateAccountTakeover called, Then high-risk action bonus not added")
    void testEvaluateAccountTakeover_ScoreAbove400_LowRiskAction() {
        AccountTakeoverEvaluationRequest req = new AccountTakeoverEvaluationRequest(
                "c-gen-act", "1.1.1.1", "fp", true, true, 5, 0, -1, -1, "GENERAL"
        );
        AccountTakeoverEvaluationResponse resp = engine.evaluateAccountTakeover(req);
        assertThat(resp.atoScore()).isEqualTo(500);
        assertThat(resp.flaggedSignals()).doesNotContain("HIGH_RISK_ACTION_ATTEMPTED_DURING_ATO_WINDOW");
    }

    @Test
    @DisplayName("Given computeSignature, When called with valid, blank, null, and invalid algorithms, Then fails closed on invalid")
    void testComputeSignature() {
        assertThat(engine.computeSignature("test-payload")).isNotBlank();
        assertThat(engine.computeSignature("test-payload", "   ")).isNotBlank();
        assertThat(engine.computeSignature("test-payload", null)).isNotBlank();

        assertThatThrownBy(() -> engine.computeSignature("test-payload", "INVALID_ALGO_XYZ"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Compliance HMAC signing failed");
    }

    @Test
    @DisplayName("Given Enums, When accessed, Then all getters and helper methods work")
    void testEnums() {
        for (FraudRiskTier tier : FraudRiskTier.values()) {
            assertThat(tier.getDescription()).isNotBlank();
            assertThat(tier.getMinScore()).isGreaterThanOrEqualTo(0);
            assertThat(tier.getMaxScore()).isGreaterThanOrEqualTo(tier.getMinScore());
        }
        assertThat(FraudRiskTier.fromScore(100)).isEqualTo(FraudRiskTier.LOW);
        assertThat(FraudRiskTier.fromScore(350)).isEqualTo(FraudRiskTier.MEDIUM);
        assertThat(FraudRiskTier.fromScore(650)).isEqualTo(FraudRiskTier.HIGH);
        assertThat(FraudRiskTier.fromScore(850)).isEqualTo(FraudRiskTier.CRITICAL);

        for (FraudAction action : FraudAction.values()) {
            assertThat(action.getDescription()).isNotBlank();
        }
        for (FraudVector vector : FraudVector.values()) {
            assertThat(vector.getDescription()).isNotBlank();
        }
    }
}
