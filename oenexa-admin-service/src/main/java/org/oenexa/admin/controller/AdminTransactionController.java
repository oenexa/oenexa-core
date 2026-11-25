package org.oenexa.admin.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.admin.dto.AdminTransactionResponse;
import org.oenexa.admin.service.AdminTransactionService;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/transactions")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminTransactionController {

    private final AdminTransactionService adminTransactionService;

    @PostMapping("/{transactionId}/review")
    public ResponseEntity<ApiResponse<AdminTransactionResponse>> reviewTransaction(
            @PathVariable("transactionId") String transactionId,
            @Valid @RequestBody AdminTransactionResponse.ReviewRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Transaction review recorded", adminTransactionService.reviewTransaction(transactionId, request)));
    }

    @GetMapping("/{transactionId}")
    public ResponseEntity<ApiResponse<AdminTransactionResponse>> getTransactionReview(
            @PathVariable("transactionId") String transactionId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Transaction review retrieved", adminTransactionService.getTransactionReview(transactionId)));
    }

    @GetMapping("/flagged")
    public ResponseEntity<ApiResponse<List<AdminTransactionResponse>>> listFlagged() {
        return ResponseEntity.ok(ApiResponse.success(
                "Flagged transactions listed", adminTransactionService.listFlaggedTransactions()));
    }
}
