package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.util.AuditSignatureUtils;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.TrustProfileEntity;
import org.oenexa.compliance.repository.TrustProfileRepository;
import org.oenexa.compliance.service.TrustEngineService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class TrustEngineServiceImpl implements TrustEngineService {

    private final TrustProfileRepository trustProfileRepository;

    @Override
    @Transactional
    public TrustScoreResponse evaluateAndRecordTrust(TrustScoreRequest request) {
        // Banking Grade Weighted Formula:
        // Score = 0.20*Identity + 0.10*Device + 0.20*(1000 - Fraud) + 0.15*(1000 - Risk)
        //       + 0.15*(1000 - AML) + 0.10*Behavioral + 0.10*Compliance
        double identityComponent = 0.20 * request.identityScore();
        double deviceComponent = 0.10 * request.deviceScore();
        double fraudComponent = 0.20 * Math.max(0, 1000 - request.fraudScore());
        double riskComponent = 0.15 * Math.max(0, 1000 - request.riskScore());
        double amlComponent = 0.15 * Math.max(0, 1000 - request.amlScore());
        double behavioralComponent = 0.10 * request.behavioralScore();
        double complianceComponent = 0.10 * request.complianceScore();

        int calculatedScore = (int) Math.round(
                identityComponent + deviceComponent + fraudComponent + riskComponent
                        + amlComponent + behavioralComponent + complianceComponent
        );
        calculatedScore = Math.max(0, Math.min(1000, calculatedScore));

        TrustTier tier = TrustTier.fromScore(calculatedScore);

        String auditPayload = String.format("TRUST:%s:SCORE=%d:TIER=%s:TIME=%s",
                request.customerId(), calculatedScore, tier.name(), LocalDateTime.now());
        String signature = AuditSignatureUtils.generateSignature(auditPayload);

        TrustProfileEntity entity = trustProfileRepository.findByCustomerId(request.customerId())
                .orElseGet(() -> {
                    TrustProfileEntity newEntity = new TrustProfileEntity();
                    newEntity.setCustomerId(request.customerId());
                    return newEntity;
                });

        entity.setTrustScore(calculatedScore);
        entity.setTrustTier(tier);
        entity.setIdentityScore(request.identityScore());
        entity.setDeviceScore(request.deviceScore());
        entity.setFraudScore(request.fraudScore());
        entity.setRiskScore(request.riskScore());
        entity.setAmlScore(request.amlScore());
        entity.setBehavioralScore(request.behavioralScore());
        entity.setComplianceScore(request.complianceScore());
        entity.setAuditSignature(signature);

        TrustProfileEntity saved = trustProfileRepository.save(entity);

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TrustScoreResponse getTrustProfile(String customerId) {
        TrustProfileEntity entity = trustProfileRepository.findByCustomerId(customerId)
                .orElseGet(() -> {
                    TrustProfileEntity defaultEntity = new TrustProfileEntity();
                    defaultEntity.setCustomerId(customerId);
                    defaultEntity.setTrustScore(500);
                    defaultEntity.setTrustTier(TrustTier.MEDIUM_RISK);
                    defaultEntity.setAuditSignature(AuditSignatureUtils.generateSignature("DEFAULT:" + customerId));
                    return defaultEntity;
                });
        return mapToResponse(entity);
    }

    private TrustScoreResponse mapToResponse(TrustProfileEntity entity) {
        return new TrustScoreResponse(
                entity.getCustomerId(),
                entity.getTrustScore(),
                entity.getTrustTier(),
                entity.getIdentityScore(),
                entity.getDeviceScore(),
                entity.getFraudScore(),
                entity.getRiskScore(),
                entity.getAmlScore(),
                entity.getBehavioralScore(),
                entity.getComplianceScore(),
                entity.getAuditSignature(),
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }
}
