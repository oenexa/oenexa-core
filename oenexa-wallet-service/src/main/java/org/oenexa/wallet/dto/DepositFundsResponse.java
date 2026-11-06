package org.oenexa.wallet.dto;

import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DepositFundsResponse(
        String depositId,
        Long walletId,
        Long userId,
        String currency,
        String blockchain,
        BigDecimal amount,
        String txHash,
        TransactionStatus status,
        BigDecimal availableBalance,
        BigDecimal totalBalance,
        LocalDateTime timestamp
) {}
