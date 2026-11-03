package org.oenexa.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.oenexa.notification.entity.NotificationChannel;
import org.oenexa.notification.template.NotificationTemplate;

import java.util.Map;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendNotificationRequest {

    private Long userId;

    @NotNull(message = "Notification channel is required")
    private NotificationChannel channel;

    @NotBlank(message = "Recipient address or phone number is required")
    private String recipient;

    private String subject;
    private NotificationTemplate template;
    private Map<String, Object> variables;
    private String rawContent;
}
