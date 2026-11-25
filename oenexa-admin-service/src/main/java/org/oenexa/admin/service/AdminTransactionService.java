package org.oenexa.admin.service;

import org.oenexa.admin.dto.AdminTransactionResponse;

import java.util.List;

public interface AdminTransactionService {
    AdminTransactionResponse reviewTransaction(String transactionId, AdminTransactionResponse.ReviewRequest request);
    AdminTransactionResponse getTransactionReview(String transactionId);
    List<AdminTransactionResponse> listFlaggedTransactions();
}
