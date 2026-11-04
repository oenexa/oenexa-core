package org.oenexa.kyc.dto.response;

import org.oenexa.common.constant.SourceOfFundsType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SourceOfFundsDto(
    Long id,
    SourceOfFundsType sourceType,
    BigDecimal annualIncome,
    String currency,
    String employerName,
    String occupation,
    boolean verified,
    String documentReference,
    LocalDateTime createdAt
) {}
