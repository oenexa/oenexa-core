package org.oenexa.securitysvc.service;

import org.oenexa.securitysvc.dto.FraudAlertResponse;
import org.oenexa.securitysvc.dto.SecurityEventResponse;

import java.math.BigDecimal;

public interface FraudDetectionService {
    FraudAlertResponse evaluateTransaction(String userId, String transactionId, BigDecimal amount);
    SecurityEventResponse recordSecurityEvent(String userId, String eventType, String ipAddress, String deviceId);
}
