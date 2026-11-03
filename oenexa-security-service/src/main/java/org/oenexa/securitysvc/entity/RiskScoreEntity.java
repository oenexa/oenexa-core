package org.oenexa.securitysvc.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

import java.math.BigDecimal;

@Entity
@Table(name = "risk_scores")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RiskScoreEntity extends AuditableEntity {

    @Column(name = "user_id")
    private String userId;

    @Column(name = "score", precision = 5, scale = 2)
    private BigDecimal score;
}
