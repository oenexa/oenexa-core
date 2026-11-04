package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.constant.PepCategory;
import org.oenexa.common.entity.AuditableEntity;

import java.util.UUID;

@Entity
@Table(name = "pep_screenings")
@Getter
@Setter
public class PepScreeningEntity extends AuditableEntity {

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "is_pep", nullable = false)
    private boolean isPep;

    @Enumerated(EnumType.STRING)
    @Column(name = "pep_category")
    private PepCategory pepCategory;

    @Column(name = "matched_name")
    private String matchedName;

    private String country;

    private String position;

    @Column(name = "confidence_score")
    private double confidenceScore;

    public PepScreeningEntity() {
        super();
    }
}
