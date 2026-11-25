package org.oenexa.notification.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponse {
    private String id;
    private String status;
    private String message;

    public NotificationResponse(String id, String status) {
        this.id = id;
        this.status = status;
    }
}
