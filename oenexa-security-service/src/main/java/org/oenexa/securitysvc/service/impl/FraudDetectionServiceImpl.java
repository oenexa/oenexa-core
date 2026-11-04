package org.oenexa.securitysvc.service.impl;

import org.oenexa.securitysvc.dto.FraudAlertResponse;
import org.oenexa.securitysvc.dto.SecurityEventResponse;
import org.oenexa.securitysvc.entity.FraudEventEntity;
import org.oenexa.securitysvc.entity.SecurityEventEntity;
import org.oenexa.securitysvc.repository.FraudEventRepository;
import org.oenexa.securitysvc.repository.SecurityEventRepository;
import org.oenexa.securitysvc.service.FraudDetectionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class FraudDetectionServiceImpl implements FraudDetectionService {

    private final FraudEventRepository fraudEventRepository;
    private final SecurityEventRepository securityEventRepository;

    public FraudDetectionServiceImpl() {
        this.fraudEventRepository = null;
        this.securityEventRepository = null;
    }

    @Autowired
    public FraudDetectionServiceImpl(FraudEventRepository fraudEventRepository,
                                     SecurityEventRepository securityEventRepository) {
        this.fraudEventRepository = fraudEventRepository;
        this.securityEventRepository = securityEventRepository;
    }

    @Override
    public FraudAlertResponse evaluateTransaction(String userId, String transactionId, BigDecimal amount) {
        if (userId == null || transactionId == null) {
            throw new IllegalArgumentException("userId and transactionId must not be null");
        }
        BigDecimal score = (amount != null && amount.compareTo(new BigDecimal("100000")) > 0)
                ? new BigDecimal("85.00")
                : new BigDecimal("12.50");

        String status = score.compareTo(new BigDecimal("50.00")) > 0 ? "FLAGGED" : "APPROVED";

        String id = UUID.randomUUID().toString();
        if (fraudEventRepository != null) {
            FraudEventEntity entity = FraudEventEntity.builder()
                    .userId(userId)
                    .transactionId(transactionId)
                    .fraudScore(score)
                    .status(status)
                    .build();
            FraudEventEntity saved = fraudEventRepository.save(entity);
            id = saved.getUuid() != null ? saved.getUuid() : String.valueOf(saved.getId());
        }

        return FraudAlertResponse.builder()
                .id(id)
                .status(status)
                .build();
    }

    @Override
    public SecurityEventResponse recordSecurityEvent(String userId, String eventType, String ipAddress, String deviceId) {
        if (userId == null || eventType == null) {
            throw new IllegalArgumentException("userId and eventType must not be null");
        }
        String id = UUID.randomUUID().toString();
        if (securityEventRepository != null) {
            SecurityEventEntity entity = SecurityEventEntity.builder()
                    .userId(userId)
                    .eventType(eventType)
                    .ipAddress(ipAddress)
                    .deviceId(deviceId)
                    .build();
            SecurityEventEntity saved = securityEventRepository.save(entity);
            id = saved.getUuid() != null ? saved.getUuid() : String.valueOf(saved.getId());
        }

        return SecurityEventResponse.builder()
                .id(id)
                .eventType(eventType)
                .build();
    }
}
