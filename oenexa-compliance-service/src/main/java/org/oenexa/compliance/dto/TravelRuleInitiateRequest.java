package org.oenexa.compliance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record TravelRuleInitiateRequest(
        @NotBlank(message = "Transaction hash is required")
        String transactionHash,

        @NotBlank(message = "Network is required")
        String network,

        @NotBlank(message = "Asset symbol is required")
        String assetSymbol,

        @NotNull(message = "Amount is required")
        @Positive(message = "Amount must be positive")
        BigDecimal amount,

        @NotNull(message = "USD value is required")
        BigDecimal usdValue,

        @NotBlank(message = "Originator customer ID is required")
        String originatorCustomerId,

        @NotBlank(message = "Originator legal name is required")
        String originatorLegalName,

        @NotBlank(message = "Originator account or wallet address is required")
        String originatorAccountOrWallet,

        String originatorAddress,
        String originatorCountry,
        String originatorNationalId,
        String originatorIdType,

        @NotBlank(message = "Originator VASP ID is required")
        String originatorVaspId,

        @NotBlank(message = "Beneficiary legal name is required")
        String beneficiaryLegalName,

        @NotBlank(message = "Beneficiary account or wallet address is required")
        String beneficiaryAccountOrWallet,

        String beneficiaryCountry,

        @NotBlank(message = "Beneficiary VASP ID is required")
        String beneficiaryVaspId
) {}
