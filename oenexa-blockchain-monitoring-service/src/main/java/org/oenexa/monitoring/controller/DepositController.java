package org.oenexa.monitoring.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.monitoring.dto.DepositTrackingResponse;
import org.oenexa.monitoring.dto.SimulateDepositRequest;
import org.oenexa.monitoring.entity.DepositStatus;
import org.oenexa.monitoring.service.DepositProcessingService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/deposits")
@RequiredArgsConstructor
public class DepositController {

    private final DepositProcessingService depositService;

    @GetMapping
    public ResponseEntity<List<DepositTrackingResponse>> getDeposits(
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) DepositStatus status) {
        if (userId != null) {
            return ResponseEntity.ok(depositService.getDepositsByUser(userId));
        }
        if (status != null) {
            return ResponseEntity.ok(depositService.getDepositsByStatus(status));
        }
        return ResponseEntity.ok(depositService.getDepositsByUser(100001L));
    }

    @GetMapping("/tx/{txHash}")
    public ResponseEntity<DepositTrackingResponse> getDepositByTxHash(@PathVariable String txHash) {
        return ResponseEntity.ok(depositService.getDepositByTxHash(txHash));
    }

    @GetMapping("/{depositId}")
    public ResponseEntity<DepositTrackingResponse> getDepositById(@PathVariable String depositId) {
        return ResponseEntity.ok(depositService.getDepositById(depositId));
    }

    @PostMapping("/simulate")
    public ResponseEntity<DepositTrackingResponse> simulateDeposit(@Valid @RequestBody SimulateDepositRequest request) {
        return ResponseEntity.ok(depositService.processSimulatedDeposit(request));
    }

    @PostMapping("/tx/{txHash}/confirm")
    public ResponseEntity<DepositTrackingResponse> updateConfirmations(
            @PathVariable String txHash,
            @RequestParam Long currentBlockNumber) {
        return ResponseEntity.ok(depositService.updateDepositConfirmations(txHash, currentBlockNumber));
    }
}
