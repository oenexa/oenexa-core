package org.oenexa.kyc.dto.response;

import org.oenexa.common.constant.SourceOfWealthType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record SourceOfWealthDto(
    Long id,
    SourceOfWealthType wealthType,
    BigDecimal estimatedNetWorth,
    String currency,
    String wealthDescription,
    boolean verified,
    LocalDateTime createdAt
) {}
