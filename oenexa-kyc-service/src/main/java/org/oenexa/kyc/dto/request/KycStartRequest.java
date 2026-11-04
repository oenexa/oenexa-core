package org.oenexa.kyc.dto.request;

import jakarta.validation.constraints.NotNull;
import org.oenexa.common.constant.KycLevel;
import org.oenexa.kyc.entity.DueDiligenceType;
import org.oenexa.kyc.entity.KycTier;

public record KycStartRequest(
    @NotNull KycLevel targetLevel,
    KycTier targetTier,
    DueDiligenceType dueDiligenceType
) {}
