package org.oenexa.ledger.controller;

import org.oenexa.common.dto.ApiResponse;
import org.oenexa.ledger.dto.AuditReconciliationResponse;
import org.oenexa.ledger.service.LedgerService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/ledger")
public class AdminLedgerController {

    private final LedgerService ledgerService;

    public AdminLedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @GetMapping("/audit")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ApiResponse<AuditReconciliationResponse>> auditReconciliation(
            @RequestParam(required = false, defaultValue = "USDT") String currency) {
        AuditReconciliationResponse response = ledgerService.auditReconcile(currency);
        return ResponseEntity.ok(ApiResponse.success("Double-entry zero-discrepancy mathematical audit completed", response));
    }
}
