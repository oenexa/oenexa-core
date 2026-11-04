package org.oenexa.kyc.dto.request;

import jakarta.validation.constraints.NotBlank;
import org.oenexa.common.constant.KycLevel;
import org.oenexa.kyc.entity.KycTier;

public record KycApprovalRequest(
    @NotBlank String adminId,
    String notes,
    KycTier approvedTier,
    KycLevel approvedLevel
) {}
