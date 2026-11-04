package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.constant.SourceOfFundsType;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "source_of_funds")
@Getter
@Setter
public class SourceOfFundsEntity extends AuditableEntity {

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false)
    private SourceOfFundsType sourceType;

    @Column(name = "annual_income", precision = 18, scale = 2)
    private BigDecimal annualIncome;

    @Column(length = 10)
    private String currency = "USD";

    @Column(name = "employer_name")
    private String employerName;

    private String occupation;

    @Column(nullable = false)
    private boolean verified = false;

    @Column(name = "document_reference")
    private String documentReference;

    public SourceOfFundsEntity() {
        super();
    }
}
