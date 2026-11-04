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
    LocalDateTime createdAt
) {}
