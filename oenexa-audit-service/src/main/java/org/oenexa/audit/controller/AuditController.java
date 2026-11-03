package org.oenexa.audit.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.audit.dto.ActivityLogResponse;
import org.oenexa.audit.dto.AuditLogResponse;
import org.oenexa.audit.dto.RecordActivityRequest;
import org.oenexa.audit.dto.RecordAuditRequest;
import org.oenexa.audit.entity.AuditEventType;
import org.oenexa.audit.entity.AuditSeverity;
import org.oenexa.audit.service.AuditService;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/audit")
@RequiredArgsConstructor
public class AuditController {

    private final AuditService auditService;

    public AuditController() {
        this.auditService = null;
    }

    @PostMapping("/logs")
    public ResponseEntity<ApiResponse<AuditLogResponse>> recordAudit(
            @Valid @RequestBody RecordAuditRequest request
    ) {
        AuditLogResponse response = auditService.recordAuditLog(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Audit log recorded successfully", response));
    }

    @PostMapping("/activity")
    public ResponseEntity<ApiResponse<ActivityLogResponse>> recordActivity(
            @Valid @RequestBody RecordActivityRequest request
    ) {
        ActivityLogResponse response = auditService.recordActivityLog(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Activity log recorded successfully", response));
    }

    @GetMapping("/correlation/{correlationId}")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> getLogsByCorrelationId(
            @PathVariable("correlationId") String correlationId
    ) {
        List<AuditLogResponse> logs = auditService.getLogsByCorrelationId(correlationId);
        return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved by correlation ID", logs));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> getLogsByUserId(
            @PathVariable("userId") Long userId
    ) {
        List<AuditLogResponse> logs = auditService.getLogsByUserId(userId);
        return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved by user ID", logs));
    }

    @GetMapping("/severity/{severity}")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> getLogsBySeverity(
            @PathVariable("severity") AuditSeverity severity
    ) {
        List<AuditLogResponse> logs = auditService.getLogsBySeverity(severity);
        return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved by severity", logs));
    }

    @GetMapping("/event-type/{eventType}")
    public ResponseEntity<ApiResponse<List<AuditLogResponse>>> getLogsByEventType(
            @PathVariable("eventType") AuditEventType eventType
    ) {
        List<AuditLogResponse> logs = auditService.getLogsByEventType(eventType);
        return ResponseEntity.ok(ApiResponse.success("Audit logs retrieved by event type", logs));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AuditLogResponse>> getAuditLogById(
            @PathVariable("id") Long id
    ) {
        AuditLogResponse response = auditService.getAuditLogById(id);
        return ResponseEntity.ok(ApiResponse.success("Audit log retrieved", response));
    }

    @GetMapping("/activity/user/{userId}")
    public ResponseEntity<ApiResponse<List<ActivityLogResponse>>> getActivityLogsByUserId(
            @PathVariable("userId") Long userId
    ) {
        List<ActivityLogResponse> logs = auditService.getActivityLogsByUserId(userId);
        return ResponseEntity.ok(ApiResponse.success("Activity logs retrieved by user ID", logs));
    }

    @GetMapping("/activity/correlation/{correlationId}")
    public ResponseEntity<ApiResponse<List<ActivityLogResponse>>> getActivityLogsByCorrelationId(
            @PathVariable("correlationId") String correlationId
    ) {
        List<ActivityLogResponse> logs = auditService.getActivityLogsByCorrelationId(correlationId);
        return ResponseEntity.ok(ApiResponse.success("Activity logs retrieved by correlation ID", logs));
    }
}
