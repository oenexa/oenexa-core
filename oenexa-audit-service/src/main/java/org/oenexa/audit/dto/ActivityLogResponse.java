package org.oenexa.audit.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ActivityLogResponse {
    private Long id;
    private String uuid;
    private String correlationId;
    private Long userId;
    private String activityType;
    private String ipAddress;
    private String userAgent;
    private String metadata;
    private String status;
    private LocalDateTime createdAt;
}
