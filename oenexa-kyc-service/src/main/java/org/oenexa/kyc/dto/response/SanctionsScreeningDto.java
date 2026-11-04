package org.oenexa.kyc.dto.response;

import org.oenexa.common.constant.SanctionsMatchType;

import java.time.LocalDateTime;

public record SanctionsScreeningDto(
    Long id,
    boolean isSanctioned,
    String listName,
    SanctionsMatchType matchType,
    String matchedEntityName,
    double matchScore,
    String sanctionProgram,
    LocalDateTime createdAt
) {}
