package org.oenexa.wallet.dto;

import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record WithdrawFundsResponse(
        String withdrawalId,
        Long walletId,
        Long userId,
        String currency,
        String blockchain,
        BigDecimal grossAmount,
        BigDecimal networkFee,
        BigDecimal netAmount,
        String destinationAddress,
        String addressTag,
        String txHash,
        TransactionStatus status,
        BigDecimal remainingBalance,
        LocalDateTime timestamp
) {
}
