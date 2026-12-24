package org.oenexa.securitysvc.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.securitysvc.dto.FraudAlertResponse;
import org.oenexa.securitysvc.dto.SecurityEventResponse;
import org.oenexa.securitysvc.entity.FraudEventEntity;
import org.oenexa.securitysvc.entity.SecurityEventEntity;
import org.oenexa.securitysvc.repository.FraudEventRepository;
import org.oenexa.securitysvc.repository.SecurityEventRepository;
import org.oenexa.securitysvc.service.FraudDetectionService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.Set;

/**
 * Multi-factor fraud scoring and security event ingestion engine.
 */
@Slf4j
@Service
public class FraudDetectionServiceImpl implements FraudDetectionService {

    @Value("${oenexa.security.fraud.critical-amount-threshold:100000.00}")
    private BigDecimal criticalAmountThreshold = new BigDecimal("100000.00");

    @Value("${oenexa.security.fraud.elevated-amount-threshold:25000.00}")
    private BigDecimal elevatedAmountThreshold = new BigDecimal("25000.00");

    @Value("${oenexa.security.fraud.score-flag-threshold:70.00}")
    private BigDecimal scoreFlagThreshold = new BigDecimal("70.00");
    private static final Set<String> HIGH_SEVERITY_EVENTS = Set.of(
            "MFA_FAILURE", "SUSPICIOUS_LOGIN", "IMPOSSIBLE_TRAVEL", "TOKEN_REPLAY", "BRUTE_FORCE"
    );

    private final FraudEventRepository fraudEventRepository;
    private final SecurityEventRepository securityEventRepository;

    public FraudDetectionServiceImpl(
            FraudEventRepository fraudEventRepository,
            SecurityEventRepository securityEventRepository
    ) {
        this.fraudEventRepository = Objects.requireNonNull(fraudEventRepository, "fraudEventRepository is required");
        this.securityEventRepository = Objects.requireNonNull(securityEventRepository, "securityEventRepository is required");
    }

    @Override
    @Transactional
    public FraudAlertResponse evaluateTransaction(String userId, String transactionId, BigDecimal amount) {
        if (userId == null || userId.isBlank() || transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("userId and transactionId must not be blank");
        }
        if (amount != null && amount.compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("amount must not be negative");
        }

        BigDecimal riskScore = new BigDecimal("10.00");
        StringBuilder reasons = new StringBuilder();

        if (amount != null && amount.compareTo(criticalAmountThreshold) >= 0) {
            riskScore = riskScore.add(new BigDecimal("65.00"));
            reasons.append("HIGH_VALUE_THRESHOLD;");
        } else if (amount != null && amount.compareTo(elevatedAmountThreshold) >= 0) {
            riskScore = riskScore.add(new BigDecimal("35.00"));
            reasons.append("ELEVATED_AMOUNT;");
        }

        long priorEvents = securityEventRepository.count();
        long userPriorSecurityEvents = securityEventRepository.findAll().stream()
                .filter(evt -> userId.equals(evt.getUserId()))
                .count();
        if (priorEvents > 0 && userPriorSecurityEvents >= 3) {
            riskScore = riskScore.add(new BigDecimal("30.00"));
            reasons.append("VELOCITY_ANOMALY;");
        }

        if (riskScore.compareTo(new BigDecimal("100.00")) > 0) {
            riskScore = new BigDecimal("100.00");
        }
        riskScore = riskScore.setScale(2, RoundingMode.HALF_UP);

        String status = riskScore.compareTo(scoreFlagThreshold) >= 0 ? "FLAGGED" : "APPROVED";
        String riskLevel = resolveRiskLevel(riskScore);

        FraudEventEntity saved = fraudEventRepository.save(FraudEventEntity.builder()
                .userId(userId)
                .transactionId(transactionId)
                .fraudScore(riskScore)
                .status(status)
                .build());

        log.info("Evaluated transaction={} for user={} score={} status={}", transactionId, userId, riskScore, status);
        return FraudAlertResponse.builder()
                .id(saved.getUuid() != null ? saved.getUuid() : String.valueOf(saved.getId()))
                .uuid(saved.getUuid())
                .userId(userId)
                .transactionId(transactionId)
                .fraudScore(riskScore)
                .riskLevel(riskLevel)
                .status(status)
                .reason(reasons.isEmpty() ? "WITHIN_POLICY" : reasons.toString())
                .evaluatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    @Transactional
    public SecurityEventResponse recordSecurityEvent(String userId, String eventType, String ipAddress, String deviceId) {
        if (userId == null || userId.isBlank() || eventType == null || eventType.isBlank()) {
            throw new IllegalArgumentException("userId and eventType must not be blank");
        }

        String normalizedType = eventType.trim().toUpperCase();
        SecurityEventEntity saved = securityEventRepository.save(SecurityEventEntity.builder()
                .userId(userId.trim())
                .eventType(normalizedType)
                .ipAddress(ipAddress)
                .deviceId(deviceId)
                .build());

        String severity = HIGH_SEVERITY_EVENTS.contains(normalizedType) ? "HIGH" : "INFO";
        return SecurityEventResponse.builder()
                .id(saved.getUuid() != null ? saved.getUuid() : String.valueOf(saved.getId()))
                .uuid(saved.getUuid())
                .userId(saved.getUserId())
                .eventType(saved.getEventType())
                .ipAddress(saved.getIpAddress())
                .deviceId(saved.getDeviceId())
                .severity(severity)
                .recordedAt(LocalDateTime.now())
                .build();
    }

    private String resolveRiskLevel(BigDecimal score) {
        if (score.compareTo(new BigDecimal("80.00")) >= 0) {
            return "CRITICAL";
        }
        if (score.compareTo(scoreFlagThreshold) >= 0) {
            return "HIGH";
        }
        if (score.compareTo(new BigDecimal("40.00")) >= 0) {
            return "MEDIUM";
        }
        return "LOW";
    }
}
