package org.oenexa.audit.service;

import org.oenexa.audit.dto.ActivityLogResponse;
import org.oenexa.audit.dto.AuditLogResponse;
import org.oenexa.audit.dto.RecordActivityRequest;
import org.oenexa.audit.dto.RecordAuditRequest;
import org.oenexa.audit.entity.AuditEventType;
import org.oenexa.audit.entity.AuditSeverity;

import java.util.List;

public interface AuditService {
    AuditLogResponse recordAuditLog(RecordAuditRequest request);
    ActivityLogResponse recordActivityLog(RecordActivityRequest request);
    List<AuditLogResponse> getLogsByCorrelationId(String correlationId);
    List<AuditLogResponse> getLogsByUserId(Long userId);
    List<AuditLogResponse> getLogsBySeverity(AuditSeverity severity);
    List<AuditLogResponse> getLogsByEventType(AuditEventType eventType);
    AuditLogResponse getAuditLogById(Long id);
    List<ActivityLogResponse> getActivityLogsByUserId(Long userId);
    List<ActivityLogResponse> getActivityLogsByCorrelationId(String correlationId);
}
