package org.oenexa.admin.controller;

import lombok.RequiredArgsConstructor;
import org.oenexa.admin.dto.AdminSystemStatusResponse;
import org.oenexa.admin.service.AdminSystemService;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/system")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminSystemController {

    private final AdminSystemService adminSystemService;

    @GetMapping("/status")
    public ResponseEntity<ApiResponse<AdminSystemStatusResponse>> getStatus() {
        return ResponseEntity.ok(ApiResponse.success("System operational status", adminSystemService.getStatus()));
    }

    @PostMapping("/controls")
    public ResponseEntity<ApiResponse<AdminSystemStatusResponse>> updateControls(
            @RequestParam("maintenanceMode") boolean maintenanceMode,
            @RequestParam("tradingHalted") boolean tradingHalted,
            @RequestParam("withdrawalsHalted") boolean withdrawalsHalted,
            @RequestParam(value = "reason", required = false) String reason,
            @RequestParam("operatorId") String operatorId
    ) {
        AdminSystemStatusResponse updated = adminSystemService.updateOperationalControls(
                maintenanceMode, tradingHalted, withdrawalsHalted, reason, operatorId);
        return ResponseEntity.ok(ApiResponse.success("Operational controls updated", updated));
    }
}
