package org.oenexa.kyc.dto.request;

import jakarta.validation.constraints.NotNull;
import org.oenexa.common.constant.SourceOfFundsType;

import java.math.BigDecimal;

public record SourceOfFundsRequest(
    @NotNull SourceOfFundsType sourceType,
    BigDecimal annualIncome,
    String currency,
    String employerName,
    String occupation,
    String documentReference
) {}
