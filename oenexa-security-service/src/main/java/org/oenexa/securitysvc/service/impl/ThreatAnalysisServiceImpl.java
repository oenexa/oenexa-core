package org.oenexa.securitysvc.service.impl;

import org.oenexa.securitysvc.entity.InvestigationEntity;
import org.oenexa.securitysvc.entity.RiskScoreEntity;
import org.oenexa.securitysvc.repository.InvestigationRepository;
import org.oenexa.securitysvc.repository.RiskScoreRepository;
import org.oenexa.securitysvc.repository.SecurityEventRepository;
import org.oenexa.securitysvc.service.DeviceFingerprintService;
import org.oenexa.securitysvc.service.ThreatAnalysisService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * Computes persistent user threat scores from device posture and historical security events,
 * opening an automated investigation when cumulative threat exceeds policy threshold.
 */
@Service
public class ThreatAnalysisServiceImpl implements ThreatAnalysisService {

    @Value("${oenexa.security.threat.investigation-threshold:70.00}")
    private BigDecimal investigationThreshold = new BigDecimal("70.00");

    private final DeviceFingerprintService deviceFingerprintService;
    private final SecurityEventRepository securityEventRepository;
    private final RiskScoreRepository riskScoreRepository;
    private final InvestigationRepository investigationRepository;

    public ThreatAnalysisServiceImpl(
            DeviceFingerprintService deviceFingerprintService,
            SecurityEventRepository securityEventRepository,
            RiskScoreRepository riskScoreRepository,
            InvestigationRepository investigationRepository
    ) {
        this.deviceFingerprintService = Objects.requireNonNull(deviceFingerprintService, "deviceFingerprintService is required");
        this.securityEventRepository = Objects.requireNonNull(securityEventRepository, "securityEventRepository is required");
        this.riskScoreRepository = Objects.requireNonNull(riskScoreRepository, "riskScoreRepository is required");
        this.investigationRepository = Objects.requireNonNull(investigationRepository, "investigationRepository is required");
    }

    @Override
    @Transactional
    public RiskScoreEntity assessUserThreatLevel(String userId, String deviceId, String userAgent, boolean knownTrustedDevice) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("userId must not be blank");
        }
        int deviceRisk = deviceFingerprintService.evaluateDeviceRiskScore(deviceId, userAgent, knownTrustedDevice);
        long suspiciousEvents = securityEventRepository.findAll().stream()
                .filter(e -> userId.equals(e.getUserId()))
                .filter(e -> "MFA_FAILURE".equals(e.getEventType()) || "SUSPICIOUS_LOGIN".equals(e.getEventType()))
                .count();

        int rawScore = Math.min(100, deviceRisk + (int) Math.min(50L, suspiciousEvents * 15L));
        BigDecimal finalScore = BigDecimal.valueOf(rawScore).setScale(2, RoundingMode.HALF_UP);

        RiskScoreEntity persistedScore = riskScoreRepository.save(RiskScoreEntity.builder()
                .userId(userId)
                .score(finalScore)
                .build());

        if (finalScore.compareTo(investigationThreshold) >= 0) {
            investigationRepository.save(InvestigationEntity.builder()
                    .entityId(userId)
                    .entityType("USER")
                    .status("OPEN")
                    .build());
        }
        return persistedScore;
    }
}
