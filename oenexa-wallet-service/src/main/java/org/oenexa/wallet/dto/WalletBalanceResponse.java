package org.oenexa.wallet.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.wallet.entity.WalletEntity.WalletType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WalletBalanceResponse {
    private Long walletId;
    private String uuid;
    private Long userId;
    private WalletType walletType;
    private String currency;
    private BigDecimal available;
    private BigDecimal locked;
    private BigDecimal total;
    private LocalDateTime lastUpdated;
}
