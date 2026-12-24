package org.oenexa.compliance.service;

import org.oenexa.common.constant.FraudType;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationRequest;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationResponse;
import org.oenexa.compliance.dto.FraudAction;
import org.oenexa.compliance.dto.FraudRiskTier;
import org.oenexa.compliance.dto.TransactionFraudEvaluationRequest;
import org.oenexa.compliance.dto.TransactionFraudEvaluationResponse;
import org.oenexa.compliance.service.helper.ComplianceAuditSigner;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
public class FraudEvaluationEngine {

    @Value("${oenexa.compliance.fraud.high-amount-multiplier:5.0}")
    private BigDecimal highAmountMultiplier = new BigDecimal("5.0");

    @Value("${oenexa.compliance.fraud.high-velocity-multiplier:3.0}")
    private BigDecimal highVelocityMultiplier = new BigDecimal("3.0");

    private final ComplianceAuditSigner auditSigner;

    public FraudEvaluationEngine() {
        this(new ComplianceAuditSigner());
    }

    @Autowired
    public FraudEvaluationEngine(ComplianceAuditSigner auditSigner) {
        this.auditSigner = auditSigner;
    }

    public TransactionFraudEvaluationResponse evaluateTransaction(TransactionFraudEvaluationRequest req) {
        int score = 50;
        List<String> signals = new ArrayList<>();
        Map<String, Integer> breakdown = new HashMap<>();
        String txType = req.transactionType() != null ? req.transactionType().toUpperCase() : "TRANSACTION";

        // 1. Account Takeover / Session Hijacking Indicators
        int atoScore = 0;
        if (req.secondsSinceLastPasswordReset() >= 0 && req.secondsSinceLastPasswordReset() < 3600
                && ("WITHDRAWAL".equals(txType) || "TRANSFER".equals(txType))) {
            atoScore += 350;
            signals.add("RAPID_WITHDRAWAL_POST_PASSWORD_RESET");
        }
        if (req.secondsSinceLastMfaChange() >= 0 && req.secondsSinceLastMfaChange() < 86400
                && ("WITHDRAWAL".equals(txType) || "TRANSFER".equals(txType))) {
            atoScore += 300;
            signals.add("WITHDRAWAL_POST_MFA_MODIFICATION");
        }
        if (atoScore > 0) {
            breakdown.put("ACCOUNT_TAKEOVER", atoScore);
            score += atoScore;
        }

        // 2. Carding, Velocity & Chargeback Risks
        int cardingScore = 0;
        if (req.recentFailedAttemptsCount() >= 5) {
            cardingScore += 350;
            signals.add("EXCESSIVE_FAILED_CHARGE_ATTEMPTS");
        } else if (req.recentFailedAttemptsCount() >= 3) {
            cardingScore += 250;
            signals.add("SUSPICIOUS_CARD_ATTEMPT_VELOCITY");
        }

        if (req.cardBinCountry() != null && req.userCountry() != null
                && !req.cardBinCountry().isBlank() && !req.userCountry().isBlank()
                && !req.cardBinCountry().equalsIgnoreCase(req.userCountry())) {
            cardingScore += 150;
            signals.add("CARD_BIN_GEO_MISMATCH");
        }
        if (cardingScore > 0) {
            breakdown.put("CARDING_VELOCITY", cardingScore);
            score += cardingScore;
        }

        // 3. Transaction Volume Anomaly
        int anomalyScore = 0;
        BigDecimal amount = req.amount() != null ? req.amount() : BigDecimal.ZERO;
        BigDecimal rolling1h = req.rolling1hVolume() != null ? req.rolling1hVolume() : BigDecimal.ZERO;
        BigDecimal avg30d = req.average30dVolume() != null ? req.average30dVolume() : BigDecimal.ZERO;
        if (avg30d.compareTo(BigDecimal.ZERO) > 0
                && amount.compareTo(avg30d.multiply(highAmountMultiplier)) >= 0) {
            anomalyScore += 250;
            signals.add("TRANSACTION_AMOUNT_500PCT_ABOVE_HISTORICAL_AVERAGE");
        }
        if (avg30d.compareTo(BigDecimal.ZERO) > 0
                && rolling1h.compareTo(avg30d.multiply(highVelocityMultiplier)) >= 0) {
            anomalyScore += 200;
            signals.add("ROLLING_1H_VOLUME_SURGE");
        }
        if (anomalyScore > 0) {
            breakdown.put("TRANSACTIONAL_ANOMALY", anomalyScore);
            score += anomalyScore;
        }

        // 4. Infrastructure & Device Threat Penalties
        int deviceScore = 0;
        if (req.isTorOrVpn()) {
            deviceScore += 150;
            signals.add("ANONYMIZED_IP_TOR_OR_VPN");
        }
        if (req.isEmulatorOrRooted()) {
            deviceScore += 200;
            signals.add("UNTRUSTED_DEVICE_EMULATOR_OR_ROOTED");
        }
        if (deviceScore > 0) {
            breakdown.put("DEVICE_THREAT", deviceScore);
            score += deviceScore;
        }

        int finalScore = Math.min(1000, score);
        FraudRiskTier riskTier = FraudRiskTier.fromScore(finalScore);
        FraudAction action = mapRiskTierToAction(riskTier);

        FraudType primaryFraudType = (atoScore > 0) ? FraudType.ACCOUNT_TAKEOVER : FraudType.TRANSACTION_FRAUD;

        String assessmentId = "FRAUD-TX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String signaturePayload = assessmentId + "|" + req.customerId() + "|" + req.transactionId() + "|" + finalScore + "|" + action.name();
        String auditSignature = computeSignature(signaturePayload);

        return new TransactionFraudEvaluationResponse(
                assessmentId,
                req.customerId(),
                req.transactionId(),
                finalScore,
                riskTier,
                action,
                primaryFraudType,
                signals,
                breakdown,
                auditSignature,
                LocalDateTime.now()
        );
    }

    public AccountTakeoverEvaluationResponse evaluateAccountTakeover(AccountTakeoverEvaluationRequest req) {
        int score = 50;
        List<String> signals = new ArrayList<>();

        if (req.secondsSincePasswordReset() >= 0 && req.secondsSincePasswordReset() < 3600) {
            score += 300;
            signals.add("PASSWORD_RESET_WITHIN_1_HOUR");
        }
        if (req.secondsSinceMfaReset() >= 0 && req.secondsSinceMfaReset() < 86400) {
            score += 250;
            signals.add("MFA_RESET_WITHIN_24_HOURS");
        }
        if (req.isNewDevice() && req.isNewIp()) {
            score += 250;
            signals.add("SIMULTANEOUS_NEW_DEVICE_AND_NEW_IP");
        }
        if (req.failedLoginCount10m() >= 5) {
            score += 200;
            signals.add("HIGH_FAILED_LOGIN_VELOCITY");
        }
        if (req.distinctIpsCount10m() >= 3) {
            score += 250;
            signals.add("CREDENTIAL_STUFFING_DISTRIBUTED_IPS");
        }

        String actionType = req.requestedAction() != null ? req.requestedAction().toUpperCase() : "GENERAL";
        if (score >= 400 && ("WITHDRAWAL".equals(actionType) || "API_KEY_CREATE".equals(actionType) || "PROFILE_UPDATE".equals(actionType))) {
            score += 150;
            signals.add("HIGH_RISK_ACTION_ATTEMPTED_DURING_ATO_WINDOW");
        }

        int finalScore = Math.min(1000, score);
        FraudRiskTier riskTier = FraudRiskTier.fromScore(finalScore);
        FraudAction action = mapRiskTierToAction(riskTier);
        boolean atoDetected = finalScore >= 600;

        String assessmentId = "FRAUD-ATO-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String signaturePayload = assessmentId + "|" + req.customerId() + "|" + finalScore + "|" + atoDetected + "|" + action.name();
        String auditSignature = computeSignature(signaturePayload);

        return new AccountTakeoverEvaluationResponse(
                assessmentId,
                req.customerId(),
                finalScore,
                riskTier,
                action,
                atoDetected,
                signals,
                auditSignature,
                LocalDateTime.now()
        );
    }

    private FraudAction mapRiskTierToAction(FraudRiskTier riskTier) {
        return switch (riskTier) {
            case CRITICAL -> FraudAction.FREEZE_IMMEDIATE;
            case HIGH -> FraudAction.MANUAL_REVIEW;
            case MEDIUM -> FraudAction.STEP_UP_CHALLENGE;
            case LOW -> FraudAction.ALLOW;
        };
    }

    public String computeSignature(String payload, String algorithm) {
        return auditSigner.sign(payload, algorithm);
    }

    public String computeSignature(String payload) {
        return computeSignature(payload, "HmacSHA256");
    }
}
