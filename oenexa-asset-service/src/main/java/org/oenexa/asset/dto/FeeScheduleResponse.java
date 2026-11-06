package org.oenexa.asset.dto;

import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FeeScheduleResponse {
    private Long id;
    private Long assetId;
    private Long networkId;
    private String tier;
    private BigDecimal makerFeePercent;
    private BigDecimal takerFeePercent;
    private BigDecimal fixedWithdrawalFee;
    private BigDecimal percentageWithdrawalFee;
    private Instant updatedAt;
}
