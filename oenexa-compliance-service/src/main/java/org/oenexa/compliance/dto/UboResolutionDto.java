package org.oenexa.compliance.dto;

import java.math.BigDecimal;
import java.util.List;

public record UboResolutionDto(
    String individualId,
    String name,
    String nationality,
    BigDecimal totalEffectivePercentage,
    boolean isDirectOwner,
    int ownershipTierDepth,
    String controlMechanism, // VOTING_EQUITY, SENIOR_MANAGING_OFFICIAL
    boolean isPep,
    boolean isSanctionListed,
    List<String> ownershipPaths
) {}
