package org.oenexa.audit.dto;

import lombok.*;
import org.oenexa.audit.entity.AuditEventType;
import org.oenexa.audit.entity.AuditSeverity;
import org.oenexa.audit.entity.AuditStatus;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditLogResponse {
    private Long id;
    private String uuid;
    private String correlationId;
    private AuditEventType eventType;
    private String action;
    private AuditSeverity severity;
    private Long userId;
    private String userEmail;
    private String entityType;
    private String entityId;
    private String ipAddress;
    private String userAgent;
    private AuditStatus status;
    private String details;
    private LocalDateTime createdAt;
}
