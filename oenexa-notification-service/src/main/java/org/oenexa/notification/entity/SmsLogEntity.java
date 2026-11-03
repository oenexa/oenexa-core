package org.oenexa.notification.entity;

import jakarta.persistence.*;
import lombok.*;
import org.oenexa.common.entity.AuditableEntity;

@Entity
@Table(name = "sms_logs")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SmsLogEntity extends AuditableEntity {

    @Column(name = "notification_id")
    private Long notificationId;

    @Column(name = "phone_number", nullable = false, length = 50)
    private String phoneNumber;

    @Column(name = "provider", length = 50)
    private String provider;

    @Column(name = "status", nullable = false, length = 30)
    private String status;
}
