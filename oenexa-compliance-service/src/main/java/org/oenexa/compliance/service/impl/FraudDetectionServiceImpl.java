package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.FraudType;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationRequest;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationResponse;
import org.oenexa.compliance.dto.FraudAction;
import org.oenexa.compliance.dto.FraudRiskTier;
import org.oenexa.compliance.dto.FraudScreeningRequest;
import org.oenexa.compliance.dto.FraudScreeningResponse;
import org.oenexa.compliance.dto.TransactionFraudEvaluationRequest;
import org.oenexa.compliance.dto.TransactionFraudEvaluationResponse;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.kafka.FraudComplianceEventPublisher;
import org.oenexa.compliance.repository.FraudAssessmentRepository;
import org.oenexa.compliance.service.FraudDetectionService;
import org.oenexa.compliance.service.FraudEvaluationEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FraudDetectionServiceImpl implements FraudDetectionService {

    private final FraudAssessmentRepository fraudAssessmentRepository;
    private final FraudEvaluationEngine fraudEvaluationEngine;
    private final FraudComplianceEventPublisher eventPublisher;

    @Override
    @Transactional
    public FraudScreeningResponse screenForFraud(FraudScreeningRequest request) {
        int score = 50;
        List<String> signals = new ArrayList<>();
        FraudType primaryType = FraudType.TRANSACTION_FRAUD;

        if (request.deepfakeSignal()) {
            score += 400;
            signals.add("BIOMETRIC_DEEPFAKE_DETECTED");
            primaryType = FraudType.DEEPFAKE;
        }
        if (request.syntheticIdentitySignal()) {
            score += 350;
            signals.add("SYNTHETIC_IDENTITY_RECORD_MISMATCH");
            primaryType = FraudType.SYNTHETIC_IDENTITY;
        }
        if (request.accountTakeoverSignal()) {
            score += 300;
            signals.add("ANOMALOUS_GEOLOCATION_AND_DEVICE_SWAP");
            primaryType = FraudType.ACCOUNT_TAKEOVER;
        }
        if (request.botSignal()) {
            score += 250;
            signals.add("AUTOMATION_FRAMEWORK_DETECTED");
            primaryType = FraudType.BOT_AUTOMATION;
        }

        score = Math.min(1000, score);
        FraudRiskTier riskTier = FraudRiskTier.fromScore(score);

        String recommendedAction;
        FraudAction action;
        if (score >= 700) {
            recommendedAction = "FREEZE";
            action = FraudAction.FREEZE_IMMEDIATE;
        } else if (score >= 400) {
            recommendedAction = "STEP_UP_MFA";
            action = FraudAction.STEP_UP_CHALLENGE;
        } else {
            recommendedAction = "ALLOW";
            action = FraudAction.ALLOW;
        }

        String assessmentId = "FRAUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String signature = fraudEvaluationEngine.computeSignature(
                assessmentId + "|" + request.customerId() + "|" + score + "|" + action.name()
        );

        FraudAssessmentEntity entity = new FraudAssessmentEntity();
        entity.setAssessmentId(assessmentId);
        entity.setCustomerId(request.customerId());
        entity.setFraudScore(score);
        entity.setRiskTier(riskTier);
        entity.setAction(action);
        entity.setFraudType(primaryType);
        entity.setSyntheticIdentity(request.syntheticIdentitySignal());
        entity.setDeepfake(request.deepfakeSignal());
        entity.setBot(request.botSignal());
        entity.setAccountTakeover(request.accountTakeoverSignal());
        entity.setFlaggedSignals(String.join(",", signals));
        entity.setRecommendedAction(recommendedAction);
        entity.setAuditSignature(signature);
        LocalDateTime now = LocalDateTime.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        FraudAssessmentEntity saved = fraudAssessmentRepository.save(entity);

        // Publish events
        publishLifecycleEvents(saved.getCustomerId(), saved.getAssessmentId(), saved.getFraudScore(), saved.getAction());

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FraudScreeningResponse> getAssessmentsByCustomer(String customerId) {
        return fraudAssessmentRepository.findByCustomerId(customerId).stream()
                .map(this::mapToResponse)
                .toList();
    }

    @Override
    @Transactional
    public TransactionFraudEvaluationResponse evaluateTransactionFraud(TransactionFraudEvaluationRequest request) {
        TransactionFraudEvaluationResponse eval = fraudEvaluationEngine.evaluateTransaction(request);

        FraudAssessmentEntity entity = new FraudAssessmentEntity();
        entity.setAssessmentId(eval.assessmentId());
        entity.setCustomerId(request.customerId());
        entity.setTransactionId(request.transactionId());
        entity.setFraudScore(eval.fraudScore());
        entity.setRiskTier(eval.riskTier());
        entity.setAction(eval.action());
        entity.setFraudType(eval.primaryFraudType());
        entity.setCardingVelocity(eval.signalBreakdown().containsKey("CARDING_VELOCITY"));
        entity.setTransactionAnomaly(eval.signalBreakdown().containsKey("TRANSACTIONAL_ANOMALY"));
        entity.setAccountTakeover(eval.signalBreakdown().containsKey("ACCOUNT_TAKEOVER"));
        entity.setFlaggedSignals(String.join(",", eval.flaggedSignals()));
        entity.setSignalBreakdown(encodeBreakdown(eval.signalBreakdown()));
        entity.setRecommendedAction(eval.action().name());
        entity.setAuditSignature(eval.auditSignature());
        LocalDateTime now = LocalDateTime.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        FraudAssessmentEntity saved = fraudAssessmentRepository.save(entity);

        // Publish events
        publishLifecycleEvents(saved.getCustomerId(), saved.getAssessmentId(), saved.getFraudScore(), saved.getAction());

        return eval;
    }

    @Override
    @Transactional
    public AccountTakeoverEvaluationResponse evaluateAccountTakeover(AccountTakeoverEvaluationRequest request) {
        AccountTakeoverEvaluationResponse eval = fraudEvaluationEngine.evaluateAccountTakeover(request);

        FraudAssessmentEntity entity = new FraudAssessmentEntity();
        entity.setAssessmentId(eval.assessmentId());
        entity.setCustomerId(request.customerId());
        entity.setFraudScore(eval.atoScore());
        entity.setRiskTier(eval.riskTier());
        entity.setAction(eval.action());
        entity.setFraudType(FraudType.ACCOUNT_TAKEOVER);
        entity.setAccountTakeover(true);
        entity.setFlaggedSignals(String.join(",", eval.flaggedSignals()));
        entity.setRecommendedAction(eval.action().name());
        entity.setAuditSignature(eval.auditSignature());
        LocalDateTime now = LocalDateTime.now();
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        FraudAssessmentEntity saved = fraudAssessmentRepository.save(entity);

        // Publish events
        publishLifecycleEvents(saved.getCustomerId(), saved.getAssessmentId(), saved.getFraudScore(), saved.getAction());

        return eval;
    }

    @Override
    @Transactional(readOnly = true)
    public TransactionFraudEvaluationResponse getAssessmentById(String assessmentId) {
        return fraudAssessmentRepository.findByAssessmentId(assessmentId)
                .map(this::mapToTransactionResponse)
                .orElseThrow(() -> new IllegalArgumentException("Fraud assessment not found: " + assessmentId));
    }

    private void publishLifecycleEvents(String customerId, String assessmentId, int score, FraudAction action) {
        PlatformEvent evalEvent = PlatformEvent.create(
                "FRAUD_EVALUATED",
                customerId,
                "FRAUD_EVALUATION",
                "Completed fraud evaluation " + assessmentId + " - Score: " + score,
                Map.of("assessmentId", assessmentId, "score", score, "action", action.name())
        );
        eventPublisher.publishFraudEvaluated(evalEvent);

        if (action == FraudAction.FREEZE_IMMEDIATE) {
            PlatformEvent highRiskEvent = PlatformEvent.create(
                    "FRAUD_HIGH_RISK_DETECTED",
                    customerId,
                    "FRAUD_CRITICAL",
                    "Critical fraud score " + score + " detected on assessment " + assessmentId,
                    Map.of("assessmentId", assessmentId, "score", score, "action", action.name())
            );
            eventPublisher.publishHighRiskDetected(highRiskEvent);
        }

        if (action != FraudAction.ALLOW) {
            PlatformEvent actionEvent = PlatformEvent.create(
                    "FRAUD_ACTION_TRIGGERED",
                    customerId,
                    "FRAUD_ACTION",
                    "Triggered compliance action " + action.name() + " for customer " + customerId,
                    Map.of("assessmentId", assessmentId, "action", action.name())
            );
            eventPublisher.publishActionTriggered(actionEvent);
        }
    }

    private FraudScreeningResponse mapToResponse(FraudAssessmentEntity entity) {
        return new FraudScreeningResponse(
                entity.getAssessmentId(),
                entity.getCustomerId(),
                entity.getFraudScore(),
                entity.getFraudType(),
                entity.isSyntheticIdentity(),
                entity.isDeepfake(),
                entity.isBot(),
                entity.isAccountTakeover(),
                entity.getRecommendedAction(),
                entity.getFlaggedSignals() != null ? entity.getFlaggedSignals() : "",
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now()
        );
    }

    private TransactionFraudEvaluationResponse mapToTransactionResponse(FraudAssessmentEntity entity) {
        List<String> signals = (entity.getFlaggedSignals() != null && !entity.getFlaggedSignals().isBlank())
                ? Arrays.asList(entity.getFlaggedSignals().split(","))
                : Collections.emptyList();

        Map<String, Integer> breakdown = parseBreakdown(entity.getSignalBreakdown());

        return new TransactionFraudEvaluationResponse(
                entity.getAssessmentId(),
                entity.getCustomerId(),
                entity.getTransactionId() != null ? entity.getTransactionId() : "N/A",
                entity.getFraudScore(),
                entity.getRiskTier() != null ? entity.getRiskTier() : FraudRiskTier.fromScore(entity.getFraudScore()),
                entity.getAction() != null ? entity.getAction() : FraudAction.ALLOW,
                entity.getFraudType() != null ? entity.getFraudType() : FraudType.TRANSACTION_FRAUD,
                signals,
                breakdown,
                entity.getAuditSignature() != null ? entity.getAuditSignature() : "SIG-DEFAULT",
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }

    private String encodeBreakdown(Map<String, Integer> breakdown) {
        if (breakdown.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Integer> entry : breakdown.entrySet()) {
            if (!sb.isEmpty()) {
                sb.append(";");
            }
            sb.append(entry.getKey()).append(":").append(entry.getValue());
        }
        return sb.toString();
    }

    private Map<String, Integer> parseBreakdown(String encoded) {
        if (encoded == null || encoded.isBlank()) {
            return Collections.emptyMap();
        }
        Map<String, Integer> map = new HashMap<>();
        String[] pairs = encoded.split(";");
        for (String pair : pairs) {
            String[] kv = pair.split(":");
            if (kv.length == 2) {
                try {
                    map.put(kv[0], Integer.parseInt(kv[1]));
                } catch (NumberFormatException ignored) {}
            }
        }
        return map;
    }
}
