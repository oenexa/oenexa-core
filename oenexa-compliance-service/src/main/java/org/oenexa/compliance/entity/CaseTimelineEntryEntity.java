package org.oenexa.compliance.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.oenexa.common.entity.AuditableEntity;
import org.oenexa.compliance.dto.CaseTimelineEventType;

@Entity
@Table(name = "case_timeline_entries")
@Getter
@Setter
@NoArgsConstructor
public class CaseTimelineEntryEntity extends AuditableEntity {

    @Column(name = "timeline_id", nullable = false, unique = true)
    private String timelineId;

    @Column(name = "case_id", nullable = false)
    private String caseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private CaseTimelineEventType eventType;

    @Column(name = "actor", nullable = false, length = 64)
    private String actor;

    @Column(name = "old_value", length = 256)
    private String oldValue;

    @Column(name = "new_value", length = 256)
    private String newValue;

    @Column(name = "notes", length = 2048)
    private String notes;

    @Column(name = "audit_signature", length = 256)
    private String auditSignature;
}
