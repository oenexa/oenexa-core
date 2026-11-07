package org.oenexa.monitoring.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.dto.MonitoredChainResponse;
import org.oenexa.monitoring.dto.RegisterMonitoredAddressRequest;
import org.oenexa.monitoring.entity.MonitoredAddressEntity;
import org.oenexa.monitoring.service.BlockchainMonitoringService;
import org.oenexa.monitoring.service.DepositProcessingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/monitoring")
@RequiredArgsConstructor
public class MonitoringController {

    private final BlockchainMonitoringService monitoringService;
    private final DepositProcessingService depositService;

    @GetMapping("/chains")
    public ResponseEntity<List<MonitoredChainResponse>> getChains() {
        return ResponseEntity.ok(monitoringService.getMonitoredChains());
    }

    @GetMapping("/chains/{blockchain}")
    public ResponseEntity<MonitoredChainResponse> getChain(@PathVariable String blockchain) {
        return ResponseEntity.ok(monitoringService.getChain(blockchain));
    }

    @PostMapping("/chains/{blockchain}/scan/{blockNumber}")
    public ResponseEntity<List<DetectedTransactionDto>> scanBlock(
            @PathVariable String blockchain,
            @PathVariable Long blockNumber) {
        return ResponseEntity.ok(monitoringService.scanBlock(blockchain, blockNumber));
    }

    @PostMapping("/scan-all")
    public ResponseEntity<Map<String, Object>> scanAll() {
        monitoringService.scanLatestBlocksForAllChains();
        return ResponseEntity.ok(Map.of("message", "Triggered scan on all active chains", "status", "SUCCESS"));
    }

    @PostMapping("/check-confirmations")
    public ResponseEntity<Map<String, Object>> checkConfirmations() {
        monitoringService.checkPendingDepositsConfirmations();
        return ResponseEntity.ok(Map.of("message", "Checked confirmations for pending deposits", "status", "SUCCESS"));
    }

    @PostMapping("/addresses")
    public ResponseEntity<Map<String, Object>> registerAddress(@Valid @RequestBody RegisterMonitoredAddressRequest request) {
        depositService.registerAddress(request);
        return ResponseEntity.ok(Map.of("message", "Address successfully registered for monitoring", "address", request.getAddress()));
    }

    @GetMapping("/addresses/user/{userId}")
    public ResponseEntity<List<MonitoredAddressEntity>> getUserAddresses(@PathVariable Long userId) {
        return ResponseEntity.ok(depositService.getUserAddresses(userId));
    }
}
