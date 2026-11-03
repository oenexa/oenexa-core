package org.oenexa.securitysvc.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;

@Entity
@Table(name = "fraud_events")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FraudEventEntity extends AuditableEntity {

    @Column(name = "user_id")
    private String userId;

    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "fraud_score", precision = 5, scale = 2)
    private BigDecimal fraudScore;

    @Column(name = "status")
    private String status;
}
