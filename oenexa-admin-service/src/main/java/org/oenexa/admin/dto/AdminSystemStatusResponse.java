package org.oenexa.admin.dto;

import java.time.Instant;

public record AdminSystemStatusResponse(
        boolean maintenanceMode,
        boolean tradingHalted,
        boolean withdrawalsHalted,
        String reason,
        String updatedBy,
        Instant updatedAt
) {
}
