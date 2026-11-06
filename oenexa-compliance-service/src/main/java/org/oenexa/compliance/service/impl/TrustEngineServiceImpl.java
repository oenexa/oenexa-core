package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.util.AuditSignatureUtils;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.BlockchainScreeningEntity;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.entity.TrustProfileEntity;
import org.oenexa.compliance.kafka.TrustEngineEventPublisher;
import org.oenexa.compliance.repository.AmlAlertRepository;
import org.oenexa.compliance.repository.BlockchainScreeningRepository;
import org.oenexa.compliance.repository.CorporateKybRepository;
import org.oenexa.compliance.repository.DeviceIntelligenceRepository;
import org.oenexa.compliance.repository.FraudAssessmentRepository;
import org.oenexa.compliance.repository.TrustProfileRepository;
import org.oenexa.compliance.service.TrustEngineService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TrustEngineServiceImpl implements TrustEngineService {

    private final TrustProfileRepository trustProfileRepository;
    private final TrustEngineEventPublisher eventPublisher;
    private final DeviceIntelligenceRepository deviceIntelligenceRepository;
    private final AmlAlertRepository amlAlertRepository;
    private final FraudAssessmentRepository fraudAssessmentRepository;
    private final BlockchainScreeningRepository blockchainScreeningRepository;
    private final CorporateKybRepository corporateKybRepository;

    @Override
    @Transactional
    public TrustScoreResponse evaluateAndRecordTrust(TrustScoreRequest request) {
        // Banking Grade 7-Vector Weighted Formula:
        // Score = 0.20*KYC + 0.15*Device + 0.20*(1000 - AML) + 0.15*(1000 - Fraud)
        //       + 0.15*(1000 - Blockchain) + 0.10*KYB + 0.05*Vintage
        // Total Weights: 0.20 + 0.15 + 0.20 + 0.15 + 0.15 + 0.10 + 0.05 = 1.00 (Max: 1000)
        double identityComponent = 0.20 * request.identityScore();
        double deviceComponent = 0.15 * request.deviceScore();
        double amlComponent = 0.20 * Math.max(0, 1000 - request.amlScore());
        double fraudComponent = 0.15 * Math.max(0, 1000 - request.fraudScore());
        double blockchainComponent = 0.15 * Math.max(0, 1000 - request.blockchainRiskScore());
        double kybComponent = 0.10 * request.kybScore();

        int vintageScore = calculateVintageScore(request.accountVintageDays(), request.behavioralScore());
        double vintageComponent = 0.05 * vintageScore;

        int calculatedScore = (int) Math.round(
                identityComponent + deviceComponent + amlComponent + fraudComponent
                        + blockchainComponent + kybComponent + vintageComponent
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
        entity.setBlockchainRiskScore(request.blockchainRiskScore());
        entity.setKybScore(request.kybScore());
        entity.setAccountVintageDays(request.accountVintageDays());
        entity.setAuditSignature(signature);

        TrustProfileEntity saved = trustProfileRepository.save(entity);
        TrustScoreResponse response = mapToResponse(saved);

        PlatformEvent event = PlatformEvent.create(
                "oenexa-compliance-service",
                request.customerId(),
                UUID.randomUUID().toString(),
                EventTopics.TRUST_EVALUATED,
                response
        );
        eventPublisher.publishTrustEvaluated(event);

        return response;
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

    @Override
    @Transactional
    public TrustScoreResponse evaluateTrustDynamically(String customerId) {
        // 1. Device intelligence
        List<DeviceIntelligenceEntity> devices = deviceIntelligenceRepository.findByCustomerId(customerId);
        int deviceScore = 800;
        if (!devices.isEmpty()) {
            DeviceIntelligenceEntity d = devices.get(devices.size() - 1);
            if (d.isRootedOrJailbroken() || d.isEmulator() || d.isTor()) {
                deviceScore = 200;
            } else if (d.isProxyOrVpn()) {
                deviceScore = 500;
            } else {
                deviceScore = 900;
            }
        }

        // 2. AML alerts
        List<AmlAlertEntity> alerts = amlAlertRepository.findByCustomerId(customerId);
        boolean hasCritical = alerts.stream().anyMatch(a -> "OPEN".equalsIgnoreCase(a.getStatus()) && "CRITICAL".equalsIgnoreCase(a.getSeverity()));
        boolean hasHigh = alerts.stream().anyMatch(a -> "OPEN".equalsIgnoreCase(a.getStatus()) && "HIGH".equalsIgnoreCase(a.getSeverity()));
        int amlScore = hasCritical ? 900 : (hasHigh ? 600 : (alerts.isEmpty() ? 50 : 200));

        // 3. Fraud assessment
        List<FraudAssessmentEntity> frauds = fraudAssessmentRepository.findByCustomerId(customerId);
        int fraudScore = frauds.isEmpty() ? 50 : frauds.get(frauds.size() - 1).getFraudScore();

        // 4. Blockchain screening
        Optional<BlockchainScreeningEntity> chainScreening = blockchainScreeningRepository.findTopByWalletAddressOrderByCreatedAtDesc(customerId);
        int blockchainRiskScore = chainScreening.map(b -> b.isBlocked() ? 900 : b.getRiskScore()).orElse(0);

        // 5. KYB check
        Optional<CorporateKybEntity> kyb = corporateKybRepository.findByBusinessId(customerId);
        int kybScore = kyb.map(k -> k.getDecision() == ComplianceDecision.APPROVED ? 950 : 300).orElse(850);

        // 6. Identity & Vintage
        int identityScore = 800;
        int vintageDays = 90;

        TrustScoreRequest dynamicRequest = new TrustScoreRequest(
                customerId, identityScore, deviceScore, fraudScore, 100, amlScore,
                800, 850, blockchainRiskScore, kybScore, vintageDays
        );

        return evaluateAndRecordTrust(dynamicRequest);
    }

    private int calculateVintageScore(int accountVintageDays, int behavioralScore) {
        if (accountVintageDays >= 365) {
            return 1000;
        } else if (accountVintageDays >= 180) {
            return 800;
        } else if (accountVintageDays >= 90) {
            return 600;
        } else if (accountVintageDays >= 30) {
            return 400;
        } else if (accountVintageDays > 0) {
            return 200;
        } else {
            return Math.max(0, Math.min(1000, behavioralScore));
        }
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
                entity.getBlockchainRiskScore(),
                entity.getKybScore(),
                entity.getAccountVintageDays(),
                entity.getAuditSignature(),
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }
}
