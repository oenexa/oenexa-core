package org.oenexa.compliance.dto;

import org.oenexa.common.constant.AmlPatternType;

import java.math.BigDecimal;

public record AmlRuleDto(
    String ruleId,
    String ruleName,
    AmlPatternType patternType,
    BigDecimal thresholdAmount,
    int windowHours,
    boolean enabled,
    String severity,
    String description
) {}
