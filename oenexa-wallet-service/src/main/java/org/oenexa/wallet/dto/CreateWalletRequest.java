package org.oenexa.wallet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.wallet.entity.WalletEntity.WalletType;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateWalletRequest {
    @NotNull(message = "User ID is required")
    private Long userId;

    @NotNull(message = "Wallet type is required")
    private WalletType walletType;

    @NotBlank(message = "Currency is required")
    @Size(min = 2, max = 10, message = "Currency code must be between 2 and 10 characters")
    private String currency;

    @Builder.Default
    private Boolean isDefault = false;
}
