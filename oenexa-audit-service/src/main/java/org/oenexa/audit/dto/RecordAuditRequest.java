package org.oenexa.audit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.oenexa.audit.entity.AuditEventType;
import org.oenexa.audit.entity.AuditSeverity;
import org.oenexa.audit.entity.AuditStatus;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecordAuditRequest {

    private String correlationId;

    @NotNull(message = "Event type is required")
    private AuditEventType eventType;

    @NotBlank(message = "Action cannot be blank")
    private String action;

    @Builder.Default
    private AuditSeverity severity = AuditSeverity.INFO;

    private Long userId;
    private String userEmail;
    private String entityType;
    private String entityId;
    private String ipAddress;
    private String userAgent;

    @Builder.Default
    private AuditStatus status = AuditStatus.SUCCESS;

    private String details;
}
