package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.constant.SanctionsMatchType;
import org.oenexa.common.entity.AuditableEntity;

import java.util.UUID;

@Entity
@Table(name = "sanctions_screenings")
@Getter
@Setter
public class SanctionsScreeningEntity extends AuditableEntity {

    @Column(name = "customer_id", nullable = false)
    private UUID customerId;

    @Column(name = "is_sanctioned", nullable = false)
    private boolean isSanctioned;

    @Column(name = "list_name", nullable = false)
    private String listName; // OFAC, UN, EU, UK_HMT, LOCAL

    @Enumerated(EnumType.STRING)
    @Column(name = "match_type", nullable = false)
    private SanctionsMatchType matchType;

    @Column(name = "matched_entity_name")
    private String matchedEntityName;

    @Column(name = "match_score")
    private double matchScore;

    @Column(name = "sanction_program")
    private String sanctionProgram;

    public SanctionsScreeningEntity() {
        super();
    }
}
