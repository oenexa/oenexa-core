package org.oenexa.kyc.dto.request;

import jakarta.validation.constraints.NotNull;
import org.oenexa.common.constant.SourceOfWealthType;

import java.math.BigDecimal;

public record SourceOfWealthRequest(
    @NotNull SourceOfWealthType wealthType,
    BigDecimal estimatedNetWorth,
    String currency,
    String wealthDescription
) {}
