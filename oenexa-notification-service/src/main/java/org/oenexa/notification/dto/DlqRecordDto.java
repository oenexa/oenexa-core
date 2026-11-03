package org.oenexa.notification.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.notification.entity.NotificationChannel;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DlqRecordDto {
    private Long id;
    private String dlqId;
    private Long originalNotificationId;
    private NotificationChannel channel;
    private String recipient;
    private String payload;
    private Integer retryCount;
    private String failureReason;
    private Boolean resolved;
    private LocalDateTime createdAt;
}
