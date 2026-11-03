package org.oenexa.banking.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.banking.entity.TransferEntity;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InitiateTransferRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    @NotNull(message = "Bank account ID is required")
    private Long bankAccountId;

    @NotNull(message = "Beneficiary ID is required")
    private Long beneficiaryId;

    @NotNull(message = "Transfer amount is required")
    @Positive(message = "Transfer amount must be strictly positive")
    private BigDecimal amount;

    @NotBlank(message = "Currency code is required")
    private String currency;

    @NotNull(message = "Transfer direction is required")
    private TransferEntity.TransferDirection direction;

    private String reference;
}
