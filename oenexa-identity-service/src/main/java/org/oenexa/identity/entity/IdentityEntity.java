package org.oenexa.identity.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.constant.IdentityStatus;
import org.oenexa.common.constant.IdentityType;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "identities", indexes = {
        @Index(name = "idx_identity_id", columnList = "identity_id", unique = true),
        @Index(name = "idx_identity_customer", columnList = "customer_id"),
        @Index(name = "idx_identity_num_country", columnList = "identity_number,country_code")
})
@Getter
@Setter
@NoArgsConstructor
public class IdentityEntity extends AuditableEntity {

    @Column(name = "identity_id", nullable = false, unique = true, length = 64)
    private String identityId;

    @Column(name = "customer_id", nullable = false, length = 64)
    private String customerId;

    @Column(name = "identity_number", nullable = false, length = 64)
    private String identityNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "identity_type", nullable = false, length = 32)
    private IdentityType identityType;

    @Enumerated(EnumType.STRING)
    @Column(name = "identity_status", nullable = false, length = 32)
    private IdentityStatus identityStatus;

    @Column(name = "country_code", nullable = false, length = 8)
    private String countryCode;

    @Column(name = "confidence_score", nullable = false)
    private int confidenceScore = 0;

    @Column(name = "risk_score", nullable = false)
    private int riskScore = 0;

    @Column(name = "version_number", nullable = false)
    private int versionNumber = 1;
}
