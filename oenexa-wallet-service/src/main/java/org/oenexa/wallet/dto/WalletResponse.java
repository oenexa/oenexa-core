package org.oenexa.wallet.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;
import org.oenexa.wallet.entity.WalletEntity.WalletType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class WalletResponse {
    private Long id;
    private String uuid;
    private Long userId;
    private WalletType walletType;
    private String currency;
    private BigDecimal balance;
    private BigDecimal lockedBalance;
    private BigDecimal totalBalance;
    private WalletStatus status;
    private Boolean isDefault;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
