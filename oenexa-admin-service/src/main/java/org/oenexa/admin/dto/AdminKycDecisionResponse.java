package org.oenexa.admin.dto;

import org.oenexa.common.constant.KycStatus;

import java.time.Instant;

public record AdminKycDecisionResponse(
        String reviewId,
        String customerId,
        KycStatus status,
        String reviewerId,
        String decisionReason,
        Instant reviewedAt
) {
}
