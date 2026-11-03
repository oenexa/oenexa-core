package org.oenexa.kyc.dto.response;

import org.oenexa.kyc.entity.KycTier;

import java.math.BigDecimal;

public record KycTierInfoDto(
        KycTier tier,
        String name,
        BigDecimal dailyLimit,
        BigDecimal monthlyLimit,
        String description
) {}
