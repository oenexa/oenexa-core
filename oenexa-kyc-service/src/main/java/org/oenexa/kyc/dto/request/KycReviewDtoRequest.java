package org.oenexa.kyc.dto.request;

import jakarta.validation.constraints.NotBlank;
import org.oenexa.kyc.entity.DueDiligenceType;

public record KycReviewDtoRequest(
    @NotBlank String adminId,
    String reviewNotes,
    DueDiligenceType targetDueDiligenceType,
    boolean triggerReKyc
) {}
