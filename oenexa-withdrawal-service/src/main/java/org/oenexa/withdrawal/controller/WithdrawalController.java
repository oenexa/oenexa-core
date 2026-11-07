package org.oenexa.withdrawal.controller;

import jakarta.validation.Valid;
import org.oenexa.withdrawal.dto.*;
import org.oenexa.withdrawal.service.WithdrawalService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/withdrawals")
public class WithdrawalController {

    private final WithdrawalService withdrawalService;

    public WithdrawalController(WithdrawalService withdrawalService) {
        this.withdrawalService = withdrawalService;
    }

    @PostMapping("/request")
    public ResponseEntity<WithdrawalResponseDto> requestWithdrawal(@Valid @RequestBody RequestWithdrawalDto request) {
        return ResponseEntity.ok(withdrawalService.requestWithdrawal(request));
    }

    @GetMapping("/{withdrawalId}")
    public ResponseEntity<WithdrawalResponseDto> getWithdrawal(@PathVariable String withdrawalId) {
        return ResponseEntity.ok(withdrawalService.getWithdrawal(withdrawalId));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<List<WithdrawalResponseDto>> getUserWithdrawals(@PathVariable String userId) {
        return ResponseEntity.ok(withdrawalService.getUserWithdrawals(userId));
    }

    @GetMapping("/pending")
    public ResponseEntity<List<WithdrawalResponseDto>> getPendingApprovals() {
        return ResponseEntity.ok(withdrawalService.getPendingApprovals());
    }

    @PostMapping("/{withdrawalId}/review")
    public ResponseEntity<WithdrawalResponseDto> adminReview(
            @PathVariable String withdrawalId,
            @Valid @RequestBody AdminReviewWithdrawalRequest request) {
        return ResponseEntity.ok(withdrawalService.adminReview(withdrawalId, request));
    }

    @PostMapping("/whitelist")
    public ResponseEntity<WhitelistResponseDto> addWhitelist(@Valid @RequestBody AddWhitelistRequest request) {
        return ResponseEntity.ok(withdrawalService.addWhitelist(request));
    }

    @GetMapping("/whitelist/user/{userId}")
    public ResponseEntity<List<WhitelistResponseDto>> getUserWhitelists(@PathVariable String userId) {
        return ResponseEntity.ok(withdrawalService.getUserWhitelists(userId));
    }

    @DeleteMapping("/whitelist/{whitelistId}")
    public ResponseEntity<Void> deleteWhitelist(@PathVariable String whitelistId) {
        withdrawalService.deleteWhitelist(whitelistId);
        return ResponseEntity.noContent().build();
    }
}
