package org.oenexa.ledger.controller;

import jakarta.validation.Valid;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.ledger.dto.*;
import org.oenexa.ledger.service.LedgerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/ledger")
public class LedgerController {

    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @GetMapping("/balances/{userId}")
    public ResponseEntity<ApiResponse<Object>> getUserBalances(
            @PathVariable Long userId,
            @RequestParam(required = false) String currency) {
        if (currency != null && !currency.isBlank()) {
            User5BalanceSummaryDto dto = ledgerService.getUserBalances(userId, currency);
            return ResponseEntity.ok(ApiResponse.success("5-balance ledger retrieved successfully", dto));
        }
        List<User5BalanceSummaryDto> list = ledgerService.getAllUserBalances(userId);
        return ResponseEntity.ok(ApiResponse.success("All 5-balance user ledgers retrieved successfully", list));
    }

    @PostMapping("/credit")
    public ResponseEntity<ApiResponse<LedgerJournalResponse>> recordDepositCredit(
            @Valid @RequestBody LedgerCreditRequest request) {
        LedgerJournalResponse response = ledgerService.recordDepositCredit(request);
        return ResponseEntity.ok(ApiResponse.success("Deposit credited to internal ledger successfully", response));
    }

    @PostMapping("/debit")
    public ResponseEntity<ApiResponse<LedgerJournalResponse>> recordWithdrawalDebit(
            @Valid @RequestBody LedgerDebitRequest request) {
        LedgerJournalResponse response = ledgerService.recordWithdrawalDebit(request);
        return ResponseEntity.ok(ApiResponse.success("Withdrawal debited from internal ledger successfully", response));
    }

    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<LedgerJournalResponse>> recordTradeTransfer(
            @Valid @RequestBody LedgerTransferRequest request) {
        LedgerJournalResponse response = ledgerService.recordTradeTransfer(request);
        return ResponseEntity.ok(ApiResponse.success("Trade transfer posted to ledger successfully", response));
    }

    @PostMapping("/lock")
    public ResponseEntity<ApiResponse<LedgerJournalResponse>> lockBalance(
            @Valid @RequestBody LedgerLockRequest request) {
        LedgerJournalResponse response = ledgerService.lockBalance(request);
        return ResponseEntity.ok(ApiResponse.success("Balance locked in internal ledger successfully", response));
    }

    @PostMapping("/unlock")
    public ResponseEntity<ApiResponse<LedgerJournalResponse>> unlockBalance(
            @Valid @RequestBody LedgerLockRequest request) {
        LedgerJournalResponse response = ledgerService.unlockBalance(request);
        return ResponseEntity.ok(ApiResponse.success("Balance unlocked in internal ledger successfully", response));
    }

    @GetMapping("/journals")
    public ResponseEntity<ApiResponse<List<LedgerJournalResponse>>> getJournals(
            @RequestParam(required = false) String currency,
            @RequestParam(required = false) String type) {
        List<LedgerJournalResponse> journals = ledgerService.getJournals(currency, type);
        return ResponseEntity.ok(ApiResponse.success("Ledger journals retrieved successfully", journals));
    }
}
