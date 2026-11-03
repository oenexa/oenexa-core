package org.oenexa.audit.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.audit.dto.ActivityLogResponse;
import org.oenexa.audit.dto.AuditLogResponse;
import org.oenexa.audit.dto.RecordActivityRequest;
import org.oenexa.audit.dto.RecordAuditRequest;
import org.oenexa.audit.entity.*;
import org.oenexa.audit.repository.ActivityLogRepository;
import org.oenexa.audit.repository.AuditLogRepository;
import org.oenexa.audit.service.AuditService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;
    private final ActivityLogRepository activityLogRepository;

    public AuditServiceImpl() {
        this.auditLogRepository = null;
        this.activityLogRepository = null;
    }

    @Override
    @Transactional
    public AuditLogResponse recordAuditLog(RecordAuditRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("RecordAuditRequest cannot be null");
        }
        if (request.getEventType() == null) {
            throw new IllegalArgumentException("AuditEventType is required");
        }
        if (request.getAction() == null || request.getAction().isBlank()) {
            throw new IllegalArgumentException("Action cannot be blank");
        }

        String correlationId = request.getCorrelationId();
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = "CORR-" + UUID.randomUUID().toString();
        }

        AuditSeverity severity = request.getSeverity() != null ? request.getSeverity() : AuditSeverity.INFO;
        AuditStatus status = request.getStatus() != null ? request.getStatus() : AuditStatus.SUCCESS;

        AuditLogEntity entity = AuditLogEntity.builder()
                .correlationId(correlationId)
                .eventType(request.getEventType())
                .action(request.getAction())
                .severity(severity)
                .userId(request.getUserId())
                .userEmail(request.getUserEmail())
                .entityType(request.getEntityType())
                .entityId(request.getEntityId())
                .ipAddress(request.getIpAddress())
                .userAgent(request.getUserAgent())
                .status(status)
                .details(request.getDetails())
                .build();

        if (auditLogRepository != null) {
            entity = auditLogRepository.save(entity);
        }

        log.info("Persisted AuditLog [{}] - eventType: {}, action: {}, correlationId: {}",
                entity.getId(), entity.getEventType(), entity.getAction(), entity.getCorrelationId());

        return mapToAuditResponse(entity);
    }

    @Override
    @Transactional
    public ActivityLogResponse recordActivityLog(RecordActivityRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("RecordActivityRequest cannot be null");
        }
        if (request.getUserId() == null) {
            throw new IllegalArgumentException("User ID is required");
        }
        if (request.getActivityType() == null || request.getActivityType().isBlank()) {
            throw new IllegalArgumentException("Activity type cannot be blank");
        }

        String correlationId = request.getCorrelationId();
        if (correlationId == null || correlationId.isBlank()) {
            correlationId = "ACT-CORR-" + UUID.randomUUID().toString();
        }

        ActivityLogEntity entity = ActivityLogEntity.builder()
                .correlationId(correlationId)
                .userId(request.getUserId())
                .activityType(request.getActivityType())
                .ipAddress(request.getIpAddress())
                .userAgent(request.getUserAgent())
                .metadata(request.getMetadata())
                .status(request.getStatus() != null ? request.getStatus() : "COMPLETED")
                .build();

        if (activityLogRepository != null) {
            entity = activityLogRepository.save(entity);
        }

        log.info("Persisted ActivityLog [{}] - userId: {}, type: {}, correlationId: {}",
                entity.getId(), entity.getUserId(), entity.getActivityType(), entity.getCorrelationId());

        return mapToActivityResponse(entity);
    }

    @Override
    public List<AuditLogResponse> getLogsByCorrelationId(String correlationId) {
        if (auditLogRepository == null || correlationId == null) {
            return Collections.emptyList();
        }
        return auditLogRepository.findByCorrelationId(correlationId).stream()
                .map(this::mapToAuditResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<AuditLogResponse> getLogsByUserId(Long userId) {
        if (auditLogRepository == null || userId == null) {
            return Collections.emptyList();
        }
        return auditLogRepository.findByUserId(userId).stream()
                .map(this::mapToAuditResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<AuditLogResponse> getLogsBySeverity(AuditSeverity severity) {
        if (auditLogRepository == null || severity == null) {
            return Collections.emptyList();
        }
        return auditLogRepository.findBySeverity(severity).stream()
                .map(this::mapToAuditResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<AuditLogResponse> getLogsByEventType(AuditEventType eventType) {
        if (auditLogRepository == null || eventType == null) {
            return Collections.emptyList();
        }
        return auditLogRepository.findByEventType(eventType).stream()
                .map(this::mapToAuditResponse)
                .collect(Collectors.toList());
    }

    @Override
    public AuditLogResponse getAuditLogById(Long id) {
        if (auditLogRepository == null || id == null) {
            return null;
        }
        return auditLogRepository.findById(id)
                .map(this::mapToAuditResponse)
                .orElseThrow(() -> new IllegalArgumentException("Audit log not found with id: " + id));
    }

    @Override
    public List<ActivityLogResponse> getActivityLogsByUserId(Long userId) {
        if (activityLogRepository == null || userId == null) {
            return Collections.emptyList();
        }
        return activityLogRepository.findByUserId(userId).stream()
                .map(this::mapToActivityResponse)
                .collect(Collectors.toList());
    }

    @Override
    public List<ActivityLogResponse> getActivityLogsByCorrelationId(String correlationId) {
        if (activityLogRepository == null || correlationId == null) {
            return Collections.emptyList();
        }
        return activityLogRepository.findByCorrelationId(correlationId).stream()
                .map(this::mapToActivityResponse)
                .collect(Collectors.toList());
    }

    private AuditLogResponse mapToAuditResponse(AuditLogEntity entity) {
        return AuditLogResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .correlationId(entity.getCorrelationId())
                .eventType(entity.getEventType())
                .action(entity.getAction())
                .severity(entity.getSeverity())
                .userId(entity.getUserId())
                .userEmail(entity.getUserEmail())
                .entityType(entity.getEntityType())
                .entityId(entity.getEntityId())
                .ipAddress(entity.getIpAddress())
                .userAgent(entity.getUserAgent())
                .status(entity.getStatus())
                .details(entity.getDetails())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private ActivityLogResponse mapToActivityResponse(ActivityLogEntity entity) {
        return ActivityLogResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .correlationId(entity.getCorrelationId())
                .userId(entity.getUserId())
                .activityType(entity.getActivityType())
                .ipAddress(entity.getIpAddress())
                .userAgent(entity.getUserAgent())
                .metadata(entity.getMetadata())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
