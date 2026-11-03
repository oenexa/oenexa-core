package org.oenexa.securitysvc.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "investigations")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvestigationEntity extends AuditableEntity {

    @Column(name = "entity_id")
    private String entityId;

    @Column(name = "entity_type")
    private String entityType;

    @Column(name = "status")
    private String status;
}
