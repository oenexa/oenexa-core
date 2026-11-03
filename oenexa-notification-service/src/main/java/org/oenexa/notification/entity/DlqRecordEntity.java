package org.oenexa.notification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "notification_dlq_records")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DlqRecordEntity extends AuditableEntity {

    @Column(name = "dlq_id", nullable = false, unique = true, length = 64)
    private String dlqId;

    @Column(name = "original_notification_id")
    private Long originalNotificationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 20)
    private NotificationChannel channel;

    @Column(name = "recipient", nullable = false, length = 150)
    private String recipient;

    @Column(name = "payload", columnDefinition = "TEXT")
    private String payload;

    @Column(name = "retry_count", nullable = false)
    private Integer retryCount;

    @Column(name = "failure_reason", columnDefinition = "TEXT")
    private String failureReason;

    @Column(name = "resolved", nullable = false)
    @Builder.Default
    private Boolean resolved = false;
}
