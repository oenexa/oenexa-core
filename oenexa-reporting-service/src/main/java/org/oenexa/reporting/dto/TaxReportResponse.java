package org.oenexa.reporting.dto;

import lombok.*;
import org.oenexa.reporting.entity.ReportStatus;
import org.oenexa.reporting.entity.TaxAccountingMethod;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxReportResponse {
    private Long id;
    private String uuid;
    private String userId;
    private Integer taxYear;
    private TaxAccountingMethod accountingMethod;
    private BigDecimal totalProceeds;
    private BigDecimal totalCostBasis;
    private BigDecimal capitalGains;
    private BigDecimal shortTermGains;
    private BigDecimal longTermGains;
    private BigDecimal netTaxLiability;
    private String currency;
    private ReportStatus status;
}
