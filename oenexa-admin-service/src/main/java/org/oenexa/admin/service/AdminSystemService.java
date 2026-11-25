package org.oenexa.admin.service;

import org.oenexa.admin.dto.AdminSystemStatusResponse;

public interface AdminSystemService {
    AdminSystemStatusResponse getStatus();
    AdminSystemStatusResponse updateOperationalControls(
            boolean maintenanceMode, boolean tradingHalted, boolean withdrawalsHalted, String reason, String operatorId);
}
