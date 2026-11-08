package org.oenexa.banking.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.banking.entity.BankingRail;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfirmBankDepositRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    @NotNull(message = "Deposit amount is required")
    @Positive(message = "Deposit amount must be strictly positive")
    private BigDecimal amount;

    @NotBlank(message = "Currency is required")
    private String currency;

    @NotNull(message = "Banking rail is required")
    private BankingRail bankingRail;

    @NotBlank(message = "Payment reference is required")
    private String paymentReference;

    private String senderIban;
    private String senderBankName;
    private String senderLegalName;
    private String proofDocumentUrl;
}
