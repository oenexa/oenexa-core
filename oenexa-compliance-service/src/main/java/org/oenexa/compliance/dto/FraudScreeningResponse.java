package org.oenexa.compliance.dto;

import org.oenexa.common.constant.FraudType;

import java.time.LocalDateTime;

public record FraudScreeningResponse(
    String assessmentId,
    String customerId,
    int fraudScore,
    FraudType fraudType,
    boolean isSyntheticIdentity,
    boolean isDeepfake,
    boolean isBot,
    boolean isAccountTakeover,
    String recommendedAction,
    String flaggedSignals,
    LocalDateTime createdAt
) {}
