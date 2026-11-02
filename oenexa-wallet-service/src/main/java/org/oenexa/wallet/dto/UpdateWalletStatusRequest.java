package org.oenexa.wallet.dto;

import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.wallet.entity.WalletEntity.WalletStatus;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateWalletStatusRequest {
    @NotNull(message = "Status is required")
    private WalletStatus status;
}
