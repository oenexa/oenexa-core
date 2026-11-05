package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.constant.SourceOfWealthType;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "source_of_wealth")
@Getter
@Setter
public class SourceOfWealthEntity extends AuditableEntity {

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Enumerated(EnumType.STRING)
    @Column(name = "wealth_type", nullable = false)
    private SourceOfWealthType wealthType;

    @Column(name = "estimated_net_worth", precision = 18, scale = 2)
    private BigDecimal estimatedNetWorth;

    @Column(length = 10)
    private String currency = "USD";

    @Column(name = "wealth_description", columnDefinition = "TEXT")
    private String wealthDescription;

    @Column(nullable = false)
    private boolean verified = false;

    public SourceOfWealthEntity() {
        super();
    }
}
