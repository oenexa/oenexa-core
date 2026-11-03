package org.oenexa.reporting.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;

@Entity
@Table(name = "tax_reports")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaxReportEntity extends AuditableEntity {

    @Column(name = "user_id", nullable = false, length = 64)
    private String userId;

    @Column(name = "tax_year", nullable = false)
    private Integer taxYear;

    @Enumerated(EnumType.STRING)
    @Column(name = "accounting_method", nullable = false, length = 32)
    private TaxAccountingMethod accountingMethod;

    @Column(name = "total_proceeds", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalProceeds;

    @Column(name = "total_cost_basis", nullable = false, precision = 19, scale = 4)
    private BigDecimal totalCostBasis;

    @Column(name = "capital_gains", nullable = false, precision = 19, scale = 4)
    private BigDecimal capitalGains;

    @Column(name = "short_term_gains", precision = 19, scale = 4)
    private BigDecimal shortTermGains;

    @Column(name = "long_term_gains", precision = 19, scale = 4)
    private BigDecimal longTermGains;

    @Column(name = "net_tax_liability", precision = 19, scale = 4)
    private BigDecimal netTaxLiability;

    @Column(name = "currency", nullable = false, length = 10)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ReportStatus status;
}
