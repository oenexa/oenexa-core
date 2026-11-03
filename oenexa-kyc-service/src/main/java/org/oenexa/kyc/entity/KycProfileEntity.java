package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

import java.util.UUID;

@Entity
@Table(name = "kyc_profiles")
@Getter
@Setter
public class KycProfileEntity extends AuditableEntity {

    @Column(nullable = false, unique = true)
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private KycStatus status = KycStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "current_tier", nullable = false)
    private KycTier currentTier = KycTier.TIER_0_UNVERIFIED;

    @Column(name = "rejection_reason")
    private String rejectionReason;

    @Column(name = "provider_reference_id")
    private String providerReferenceId;

    public KycProfileEntity() {
        super();
    }
}
