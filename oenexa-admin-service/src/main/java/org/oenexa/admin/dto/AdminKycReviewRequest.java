package org.oenexa.admin.dto;

import jakarta.validation.constraints.NotBlank;
import org.oenexa.common.constant.KycStatus;

public record AdminKycReviewRequest(
        @NotBlank(message = "customerId is required") String customerId,
        KycStatus targetStatus,
        @NotBlank(message = "reviewerId is required") String reviewerId,
        @NotBlank(message = "decisionReason is required") String decisionReason
) {
}
