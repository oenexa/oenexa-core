package org.oenexa.reporting.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.oenexa.reporting.entity.TaxAccountingMethod;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateTaxReportRequest {

    @NotBlank(message = "userId is required")
    private String userId;

    @NotNull(message = "taxYear is required")
    @Min(value = 2000, message = "taxYear must be 2000 or later")
    private Integer taxYear;

    @NotNull(message = "accountingMethod is required")
    private TaxAccountingMethod accountingMethod;

    @NotNull(message = "totalProceeds is required")
    private BigDecimal totalProceeds;

    @NotNull(message = "totalCostBasis is required")
    private BigDecimal totalCostBasis;

    private BigDecimal shortTermProceeds;
    private BigDecimal shortTermCostBasis;
    private String currency;
}
