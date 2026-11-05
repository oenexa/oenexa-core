package org.oenexa.compliance.dto;

import org.oenexa.common.constant.AmlPatternType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AmlAlertDto(
    String alertId,
    String customerId,
    AmlPatternType patternType,
    BigDecimal amount,
    String currency,
    String transactionId,
    String severity,
    String status,
    boolean sarFiled,
    String sarReference,
    String narrative,
    LocalDateTime createdAt,
    String counterpartyId,
    String counterpartyJurisdiction,
    int riskScore,
    String auditSignature
) {
    public AmlAlertDto(
            String alertId,
            String customerId,
            AmlPatternType patternType,
            BigDecimal amount,
            String currency,
            String transactionId,
            String severity,
            String status,
            boolean sarFiled,
            String sarReference,
            String narrative,
            LocalDateTime createdAt
    ) {
        this(alertId, customerId, patternType, amount, currency, transactionId, severity, status, sarFiled,
                sarReference, narrative, createdAt, null, null, 0, null);
    }
}
