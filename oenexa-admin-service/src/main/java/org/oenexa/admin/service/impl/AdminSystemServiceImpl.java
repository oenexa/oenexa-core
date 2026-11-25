package org.oenexa.admin.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.admin.dto.AdminSystemStatusResponse;
import org.oenexa.admin.service.AdminSystemService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Manages global emergency kill-switches (maintenance mode, trading halt, withdrawal freeze).
 */
@Slf4j
@Service
public class AdminSystemServiceImpl implements AdminSystemService {

    private final AtomicReference<AdminSystemStatusResponse> currentStatus = new AtomicReference<>(
            new AdminSystemStatusResponse(false, false, false, "NOMINAL_OPERATIONS", "SYSTEM", Instant.now())
    );

    @Override
    public AdminSystemStatusResponse getStatus() {
        return currentStatus.get();
    }

    @Override
    public AdminSystemStatusResponse updateOperationalControls(
            boolean maintenanceMode, boolean tradingHalted, boolean withdrawalsHalted, String reason, String operatorId
    ) {
        if (operatorId == null || operatorId.isBlank()) {
            throw new IllegalArgumentException("operatorId is required");
        }
        AdminSystemStatusResponse updated = new AdminSystemStatusResponse(
                maintenanceMode,
                tradingHalted,
                withdrawalsHalted,
                (reason != null && !reason.isBlank()) ? reason.trim() : "OPERATOR_OVERRIDE",
                operatorId.trim(),
                Instant.now()
        );
        currentStatus.set(updated);
        log.warn("System operational controls updated: maintenance={}, tradingHalted={}, withdrawalsHalted={}, by={}",
                maintenanceMode, tradingHalted, withdrawalsHalted, operatorId);
        return updated;
    }
}
