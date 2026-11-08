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
public class InitiateBankWithdrawalRequest {

    @NotNull(message = "User ID is required")
    private Long userId;

    @NotNull(message = "Withdrawal amount is required")
    @Positive(message = "Withdrawal amount must be strictly positive")
    private BigDecimal amount;

    @NotBlank(message = "Currency is required")
    private String currency;

    @NotNull(message = "Banking rail is required")
    private BankingRail bankingRail;

    @NotBlank(message = "Beneficiary legal name is required")
    private String beneficiaryName;

    private String beneficiaryIban;
    private String beneficiaryAccountNumber;
    private String beneficiaryRoutingNumber;
    private String beneficiarySortCode;
    private String beneficiaryBicSwift;

    @NotBlank(message = "Beneficiary bank name is required")
    private String beneficiaryBankName;

    private String beneficiaryBankCountry;

    @NotBlank(message = "Two-factor authentication PIN is required")
    private String twoFactorPin;
}
