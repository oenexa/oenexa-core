package org.oenexa.kyc.dto.response;

import org.oenexa.common.constant.PepCategory;

import java.time.LocalDateTime;

public record PepScreeningDto(
    Long id,
    boolean isPep,
    PepCategory pepCategory,
    String matchedName,
    String country,
    String position,
    double confidenceScore,
    LocalDateTime createdAt
) {}
