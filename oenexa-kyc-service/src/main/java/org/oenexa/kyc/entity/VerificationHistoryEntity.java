package org.oenexa.kyc.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "verification_history")
@Getter
@Setter
public class VerificationHistoryEntity extends AuditableEntity {

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "action", nullable = false, length = 100)
    private String action;

    @Column(name = "status", nullable = false, length = 50)
    private String status;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    @Column(name = "verified_by")
    private Long verifiedBy;

    public VerificationHistoryEntity() {
        super();
    }
}
