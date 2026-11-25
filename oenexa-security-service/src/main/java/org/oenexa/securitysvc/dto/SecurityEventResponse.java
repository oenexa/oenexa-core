package org.oenexa.securitysvc.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SecurityEventResponse {
    private String id;
    private String uuid;
    private String userId;
    private String eventType;
    private String ipAddress;
    private String deviceId;
    private String severity;
    private LocalDateTime recordedAt;
}
