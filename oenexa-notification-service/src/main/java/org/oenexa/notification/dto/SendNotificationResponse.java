package org.oenexa.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.notification.entity.NotificationChannel;
import org.oenexa.notification.entity.NotificationStatus;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendNotificationResponse {
    private Long id;
    private String uuid;
    private Long userId;
    private NotificationChannel channel;
    private String recipient;
    private String subject;
    private String renderedContent;
    private NotificationStatus status;
    private String providerUsed;
    private Integer retryCount;
    private String dlqReason;
    private LocalDateTime createdAt;
}
