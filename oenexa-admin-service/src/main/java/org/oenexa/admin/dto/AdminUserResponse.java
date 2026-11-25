package org.oenexa.admin.dto;

import org.oenexa.common.constant.AccountStatus;
import org.oenexa.common.constant.AccountTier;

import java.time.Instant;

public record AdminUserResponse(
        String userId,
        String email,
        AccountStatus status,
        AccountTier tier,
        String statusReason,
        String updatedBy,
        Instant updatedAt
) {
}
