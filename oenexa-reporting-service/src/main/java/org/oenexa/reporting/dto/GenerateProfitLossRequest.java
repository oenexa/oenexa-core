package org.oenexa.reporting.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.oenexa.reporting.entity.ReportPeriod;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateProfitLossRequest {

    @NotBlank(message = "userId is required")
    private String userId;

    @NotNull(message = "period is required")
    private ReportPeriod period;

    @NotNull(message = "startDate is required")
    private LocalDate startDate;

    @NotNull(message = "endDate is required")
    private LocalDate endDate;

    @NotNull(message = "realizedPnl is required")
    private BigDecimal realizedPnl;

    @NotNull(message = "unrealizedPnl is required")
    private BigDecimal unrealizedPnl;

    @NotNull(message = "totalFeesPaid is required")
    private BigDecimal totalFeesPaid;

    @NotNull(message = "totalTrades is required")
    private Integer totalTrades;

    @NotNull(message = "winningTrades is required")
    private Integer winningTrades;

    private String currency;
}
