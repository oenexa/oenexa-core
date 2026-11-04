package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.FraudType;
import org.oenexa.compliance.dto.FraudScreeningRequest;
import org.oenexa.compliance.dto.FraudScreeningResponse;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.repository.FraudAssessmentRepository;
import org.oenexa.compliance.service.FraudDetectionService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class FraudDetectionServiceImpl implements FraudDetectionService {

    private final FraudAssessmentRepository fraudAssessmentRepository;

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

        String recommendedAction;
        if (score >= 700) {
            recommendedAction = "FREEZE";
        } else if (score >= 400) {
            recommendedAction = "STEP_UP_MFA";
        } else {
            recommendedAction = "ALLOW";
        }

        FraudAssessmentEntity entity = new FraudAssessmentEntity();
        entity.setAssessmentId("FRAUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        entity.setCustomerId(request.customerId());
        entity.setFraudScore(score);
        entity.setFraudType(primaryType);
        entity.setSyntheticIdentity(request.syntheticIdentitySignal());
        entity.setDeepfake(request.deepfakeSignal());
        entity.setBot(request.botSignal());
        entity.setAccountTakeover(request.accountTakeoverSignal());
        entity.setFlaggedSignals(String.join(",", signals));
        entity.setRecommendedAction(recommendedAction);

        FraudAssessmentEntity saved = fraudAssessmentRepository.save(entity);
        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FraudScreeningResponse> getAssessmentsByCustomer(String customerId) {
        return fraudAssessmentRepository.findByCustomerId(customerId).stream()
                .map(this::mapToResponse)
                .toList();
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
                entity.getFlaggedSignals(),
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now()
        );
    }
}
