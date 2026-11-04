package org.oenexa.wallet.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionStatus;
import org.oenexa.wallet.entity.WalletTransactionEntity.TransactionType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WalletTransactionResponse {
    private Long id;
    private String uuid;
    private Long walletId;
    private Long userId;
    private TransactionType transactionType;
    private BigDecimal amount;
    private BigDecimal fee;
    private String currency;
    private TransactionStatus status;
    private String referenceId;
    private String description;
    private LocalDateTime createdAt;
}
