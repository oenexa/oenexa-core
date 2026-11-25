package org.oenexa.admin.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.admin.dto.AdminTransactionResponse;
import org.oenexa.admin.service.AdminTransactionService;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Administrative transaction hold, release, and compliance freeze review service.
 */
@Slf4j
@Service
public class AdminTransactionServiceImpl implements AdminTransactionService {

    private static final Set<String> ALLOWED_ACTIONS = Set.of("HOLD", "APPROVE", "FREEZE", "REJECT");

    private final Map<String, AdminTransactionResponse> reviewsByTxId = new ConcurrentHashMap<>();

    @Override
    public AdminTransactionResponse reviewTransaction(String transactionId, AdminTransactionResponse.ReviewRequest request) {
        if (transactionId == null || transactionId.isBlank() || request == null
                || request.userId() == null || request.userId().isBlank()
                || request.asset() == null || request.asset().isBlank()
                || request.action() == null || request.action().isBlank()
                || request.reviewerId() == null || request.reviewerId().isBlank()) {
            throw new IllegalArgumentException("transactionId, userId, asset, action, and reviewerId are required");
        }
        if (request.amount() != null && request.amount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("amount must be positive when provided");
        }
        String action = request.action().trim().toUpperCase();
        if (!ALLOWED_ACTIONS.contains(action)) {
            throw new IllegalArgumentException("Unsupported admin transaction action: " + action);
        }
        AdminTransactionResponse record = new AdminTransactionResponse(
                transactionId.trim(),
                request.userId().trim(),
                request.asset().trim().toUpperCase(),
                request.amount() != null ? request.amount() : BigDecimal.ZERO,
                action,
                request.note() != null ? request.note().trim() : "",
                request.reviewerId().trim(),
                Instant.now()
        );
        reviewsByTxId.put(record.transactionId(), record);
        log.info("Admin transaction action applied: txId={}, action={}, by={}",
                record.transactionId(), record.state(), record.reviewedBy());
        return record;
    }

    @Override
    public AdminTransactionResponse getTransactionReview(String transactionId) {
        if (transactionId == null || transactionId.isBlank()) {
            throw new IllegalArgumentException("transactionId must not be blank");
        }
        AdminTransactionResponse found = reviewsByTxId.get(transactionId.trim());
        if (found == null) {
            throw new ResourceNotFoundException("TransactionReview", "transactionId", transactionId);
        }
        return found;
    }

    @Override
    public List<AdminTransactionResponse> listFlaggedTransactions() {
        return reviewsByTxId.values().stream()
                .filter(tx -> "HOLD".equals(tx.state()) || "FREEZE".equals(tx.state()))
                .toList();
    }
}
