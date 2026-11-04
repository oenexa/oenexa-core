package org.oenexa.identity.dto;

import org.oenexa.common.constant.IdentityStatus;
import org.oenexa.common.constant.IdentityType;

import java.time.LocalDateTime;

public record IdentityDto(
    String identityId,
    String customerId,
    String identityNumber,
    IdentityType identityType,
    IdentityStatus identityStatus,
    String countryCode,
    int confidenceScore,
    int riskScore,
    int versionNumber,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
