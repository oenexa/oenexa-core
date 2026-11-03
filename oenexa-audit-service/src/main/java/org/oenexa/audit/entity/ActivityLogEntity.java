package org.oenexa.audit.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "activity_logs", indexes = {
        @Index(name = "idx_act_corr_id", columnList = "correlation_id"),
        @Index(name = "idx_act_user_id", columnList = "user_id")
})
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivityLogEntity extends AuditableEntity {

    @Column(name = "correlation_id", nullable = false, length = 64)
    private String correlationId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "activity_type", nullable = false, length = 100)
    private String activityType;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    @Column(name = "user_agent", length = 255)
    private String userAgent;

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    @Column(name = "status", length = 30)
    @Builder.Default
    private String status = "COMPLETED";
}
