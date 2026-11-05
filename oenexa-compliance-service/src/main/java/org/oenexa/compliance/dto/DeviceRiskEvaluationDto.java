package org.oenexa.compliance.dto;

import java.time.LocalDateTime;
import java.util.List;

public record DeviceRiskEvaluationDto(
    String deviceId,
    String customerId,
    int deviceTrustScore,
    String riskRating,
    String recommendation,
    boolean tamperingDetected,
    boolean networkRiskDetected,
    boolean impossibleTravelDetected,
    boolean locationSpoofingDetected,
    boolean multiAccountingRisk,
    List<String> riskReasons,
    String auditSignature,
    LocalDateTime evaluatedAt
) {}
