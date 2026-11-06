package org.oenexa.wallet.controller;

import jakarta.validation.Valid;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.service.HotColdCustodyService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/custody")
public class AdminCustodyController {

    private final HotColdCustodyService hotColdCustodyService;

    public AdminCustodyController(HotColdCustodyService hotColdCustodyService) {
        this.hotColdCustodyService = hotColdCustodyService;
    }

    @GetMapping("/vaults")
    public ResponseEntity<ApiResponse<List<CustodyVaultResponse>>> getAllVaults() {
        List<CustodyVaultResponse> vaults = hotColdCustodyService.getAllVaults();
        return ResponseEntity.ok(ApiResponse.success("Institutional custody vaults retrieved successfully", vaults));
    }

    @GetMapping("/vaults/{currency}")
    public ResponseEntity<ApiResponse<List<CustodyVaultResponse>>> getVaultsByCurrency(@PathVariable String currency) {
        List<CustodyVaultResponse> vaults = hotColdCustodyService.getVaultsByCurrency(currency);
        return ResponseEntity.ok(ApiResponse.success("Custody vaults retrieved for " + currency, vaults));
    }

    @PostMapping("/sweep")
    public ResponseEntity<ApiResponse<CustodySweepResponse>> executeSweep(
            @Valid @RequestBody CustodySweepRequest request) {
        CustodySweepResponse sweep = hotColdCustodyService.executeSweep(request);
        return ResponseEntity.ok(ApiResponse.success("Custody sweep executed successfully", sweep));
    }

    @PostMapping("/rebalance")
    public ResponseEntity<ApiResponse<RebalanceCustodyResponse>> rebalanceCustody(
            @RequestBody(required = false) RebalanceCustodyRequest request) {
        String currency = (request != null && request.currency() != null) ? request.currency() : "USDT";
        RebalanceCustodyResponse response = hotColdCustodyService.rebalanceCustody(currency);
        return ResponseEntity.ok(ApiResponse.success("Custody 95/5 Hot/Cold rebalancing evaluated", response));
    }

    @GetMapping("/sweeps")
    public ResponseEntity<ApiResponse<List<CustodySweepResponse>>> getSweeps(
            @RequestParam(required = false) String currency) {
        List<CustodySweepResponse> sweeps = hotColdCustodyService.getSweeps(currency);
        return ResponseEntity.ok(ApiResponse.success("Custody sweep history retrieved successfully", sweeps));
    }
}
