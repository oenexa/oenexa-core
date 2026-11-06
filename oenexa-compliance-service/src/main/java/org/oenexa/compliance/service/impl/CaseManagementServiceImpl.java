package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.AddCaseNoteRequest;
import org.oenexa.compliance.dto.AddEvidenceRequest;
import org.oenexa.compliance.dto.CaseActionRequest;
import org.oenexa.compliance.dto.CaseTimelineEntryDto;
import org.oenexa.compliance.dto.CaseTimelineEventType;
import org.oenexa.compliance.dto.ComplianceCaseDto;
import org.oenexa.compliance.dto.EvidenceAttachmentDto;
import org.oenexa.compliance.dto.RegulatoryFilingLinkRequest;
import org.oenexa.compliance.entity.CaseTimelineEntryEntity;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.oenexa.compliance.entity.EvidenceAttachmentEntity;
import org.oenexa.compliance.kafka.CaseManagementEventPublisher;
import org.oenexa.compliance.repository.CaseTimelineEntryRepository;
import org.oenexa.compliance.repository.ComplianceCaseRepository;
import org.oenexa.compliance.repository.EvidenceAttachmentRepository;
import org.oenexa.compliance.service.CaseManagementService;
import org.oenexa.compliance.service.CaseStateMachineEngine;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CaseManagementServiceImpl implements CaseManagementService {

    private final ComplianceCaseRepository complianceCaseRepository;
    private final EvidenceAttachmentRepository evidenceAttachmentRepository;
    private final CaseTimelineEntryRepository timelineRepository;
    private final CaseStateMachineEngine stateMachineEngine;
    private final CaseManagementEventPublisher eventPublisher;

    @Override
    @Transactional
    public ComplianceCaseDto createCase(String customerId, String priority, String reason) {
        String caseId = "CASE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String chosenPriority = (priority != null && !priority.isBlank()) ? priority.toUpperCase() : "MEDIUM";
        String chosenReason = (reason != null && !reason.isBlank()) ? reason : "Compliance case flagged by automated rule";

        String signature = stateMachineEngine.computeSignature(caseId + "|" + customerId + "|OPEN|" + chosenPriority);

        LocalDateTime now = LocalDateTime.now();
        ComplianceCaseEntity entity = new ComplianceCaseEntity();
        entity.setCaseId(caseId);
        entity.setCustomerId(customerId);
        entity.setStatus(ComplianceCaseStatus.OPEN);
        entity.setPriority(chosenPriority);
        entity.setReason(chosenReason);
        entity.setRegulatoryAgency("FINCEN");
        entity.setFilingStatus("DRAFT");
        entity.setAuditSignature(signature);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        ComplianceCaseEntity saved = complianceCaseRepository.save(entity);

        // Record initial timeline entry
        recordTimeline(caseId, CaseTimelineEventType.CASE_CREATED, "SYSTEM", null, ComplianceCaseStatus.OPEN.name(), chosenReason);

        // Publish Kafka event
        PlatformEvent event = PlatformEvent.create(
                "COMPLIANCE_CASE_CREATED",
                customerId,
                "CASE_CREATED",
                "Created compliance case " + caseId + " for customer " + customerId,
                Map.of("caseId", caseId, "status", ComplianceCaseStatus.OPEN.name(), "priority", chosenPriority)
        );
        eventPublisher.publishCaseCreated(event);

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public ComplianceCaseDto progressCase(CaseActionRequest request) {
        ComplianceCaseEntity entity = complianceCaseRepository.findByCaseId(request.caseId())
                .orElseThrow(() -> new ResourceNotFoundException("Compliance Case not found with id: " + request.caseId()));

        ComplianceCaseStatus oldStatus = entity.getStatus();
        ComplianceCaseStatus targetStatus = request.targetStatus();

        stateMachineEngine.validateTransition(oldStatus, targetStatus);

        entity.setStatus(targetStatus);
        String actor = (request.assignedOfficer() != null && !request.assignedOfficer().isBlank())
                ? request.assignedOfficer()
                : (entity.getAssignedOfficer() != null ? entity.getAssignedOfficer() : "SYSTEM");

        if (request.assignedOfficer() != null) {
            entity.setAssignedOfficer(request.assignedOfficer());
        }
        if (request.decision() != null) {
            entity.setDecision(request.decision());
        }
        if (request.decisionNotes() != null) {
            entity.setDecisionNotes(request.decisionNotes());
        }
        if (request.sarReference() != null) {
            entity.setSarReference(request.sarReference());
        }

        String signature = stateMachineEngine.computeSignature(
                entity.getCaseId() + "|" + oldStatus + "|" + targetStatus + "|" + actor + "|" + entity.getDecision()
        );
        entity.setAuditSignature(signature);
        entity.setUpdatedAt(LocalDateTime.now());

        ComplianceCaseEntity updated = complianceCaseRepository.save(entity);

        // Timeline entry
        String notes = request.decisionNotes() != null ? request.decisionNotes() : ("Status transitioned to " + targetStatus);
        CaseTimelineEventType eventType = (request.decision() != null)
                ? CaseTimelineEventType.DECISION_RECORDED
                : CaseTimelineEventType.STATUS_CHANGED;
        recordTimeline(entity.getCaseId(), eventType, actor, oldStatus.name(), targetStatus.name(), notes);

        // Event publishing
        PlatformEvent event = PlatformEvent.create(
                "COMPLIANCE_CASE_STATUS_CHANGED",
                entity.getCustomerId(),
                "CASE_PROGRESSION",
                "Case " + entity.getCaseId() + " moved to " + targetStatus,
                Map.of("caseId", entity.getCaseId(), "oldStatus", oldStatus.name(), "newStatus", targetStatus.name(), "actor", actor)
        );

        if (targetStatus == ComplianceCaseStatus.ESCALATED) {
            eventPublisher.publishCaseEscalated(event);
        } else if (targetStatus == ComplianceCaseStatus.CLOSED) {
            eventPublisher.publishCaseClosed(event);
        } else {
            eventPublisher.publishCaseStatusChanged(event);
        }

        return mapToDto(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public ComplianceCaseDto getCase(String caseId) {
        ComplianceCaseEntity entity = complianceCaseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Compliance Case not found with id: " + caseId));
        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ComplianceCaseDto> getCasesByCustomer(String customerId) {
        return complianceCaseRepository.findByCustomerId(customerId).stream()
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional
    public EvidenceAttachmentDto addEvidence(AddEvidenceRequest request) {
        ComplianceCaseEntity caseEntity = complianceCaseRepository.findByCaseId(request.caseId())
                .orElseThrow(() -> new ResourceNotFoundException("Compliance Case not found with id: " + request.caseId()));

        String attachmentId = "EVD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String signature = stateMachineEngine.computeSignature(
                attachmentId + "|" + request.caseId() + "|" + request.fileHashSha256() + "|" + request.uploaderOfficerId()
        );

        LocalDateTime now = LocalDateTime.now();
        EvidenceAttachmentEntity entity = new EvidenceAttachmentEntity();
        entity.setAttachmentId(attachmentId);
        entity.setCaseId(request.caseId());
        entity.setFileName(request.fileName());
        entity.setFileType(request.fileType());
        entity.setFileHashSha256(request.fileHashSha256());
        entity.setFileSizeBytes(request.fileSizeBytes());
        entity.setStorageUri(request.storageUri());
        entity.setUploaderOfficerId(request.uploaderOfficerId());
        entity.setDescription(request.description() != null ? request.description() : "Evidence file uploaded to locker");
        entity.setAuditSignature(signature);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        EvidenceAttachmentEntity saved = evidenceAttachmentRepository.save(entity);

        // Timeline entry
        recordTimeline(
                request.caseId(),
                CaseTimelineEventType.EVIDENCE_ATTACHED,
                request.uploaderOfficerId(),
                null,
                request.fileName(),
                "Attached " + request.fileType() + " evidence: " + entity.getDescription()
        );

        // Publish event
        PlatformEvent event = PlatformEvent.create(
                "COMPLIANCE_CASE_EVIDENCE_ATTACHED",
                caseEntity.getCustomerId(),
                "EVIDENCE_ATTACHED",
                "Evidence " + attachmentId + " attached to case " + request.caseId(),
                Map.of("caseId", request.caseId(), "attachmentId", attachmentId, "fileType", request.fileType().name())
        );
        eventPublisher.publishEvidenceAttached(event);

        return mapEvidenceToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvidenceAttachmentDto> getEvidenceByCase(String caseId) {
        return evidenceAttachmentRepository.findByCaseId(caseId).stream()
                .map(this::mapEvidenceToDto)
                .toList();
    }

    @Override
    @Transactional
    public CaseTimelineEntryDto addCaseNote(AddCaseNoteRequest request) {
        complianceCaseRepository.findByCaseId(request.caseId())
                .orElseThrow(() -> new ResourceNotFoundException("Compliance Case not found with id: " + request.caseId()));

        CaseTimelineEntryEntity saved = recordTimeline(
                request.caseId(),
                CaseTimelineEventType.NOTE_ADDED,
                request.officerId(),
                null,
                null,
                request.notes()
        );
        return mapTimelineToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CaseTimelineEntryDto> getTimelineByCase(String caseId) {
        return timelineRepository.findByCaseIdOrderByCreatedAtAsc(caseId).stream()
                .map(this::mapTimelineToDto)
                .toList();
    }

    @Override
    @Transactional
    public ComplianceCaseDto linkRegulatoryFiling(RegulatoryFilingLinkRequest request) {
        ComplianceCaseEntity entity = complianceCaseRepository.findByCaseId(request.caseId())
                .orElseThrow(() -> new ResourceNotFoundException("Compliance Case not found with id: " + request.caseId()));

        String agency = (request.regulatoryAgency() != null && !request.regulatoryAgency().isBlank()) ? request.regulatoryAgency() : "FINCEN";
        String filingStatus = (request.filingStatus() != null && !request.filingStatus().isBlank()) ? request.filingStatus() : "SUBMITTED";
        String officer = (request.filingOfficer() != null && !request.filingOfficer().isBlank()) ? request.filingOfficer() : "SYSTEM";

        entity.setSarReference(request.sarReference());
        entity.setRegulatoryAgency(agency);
        entity.setFilingStatus(filingStatus);
        entity.setUpdatedAt(LocalDateTime.now());

        String signature = stateMachineEngine.computeSignature(
                entity.getCaseId() + "|REGULATORY_LINK|" + request.sarReference() + "|" + agency
        );
        entity.setAuditSignature(signature);

        ComplianceCaseEntity updated = complianceCaseRepository.save(entity);

        // Timeline entry
        String notes = (request.notes() != null && !request.notes().isBlank()) ? request.notes() : ("Linked to " + agency + " filing " + request.sarReference());
        recordTimeline(entity.getCaseId(), CaseTimelineEventType.SAR_LINKED, officer, null, request.sarReference(), notes);

        return mapToDto(updated);
    }

    private CaseTimelineEntryEntity recordTimeline(String caseId, CaseTimelineEventType eventType, String actor, String oldVal, String newVal, String notes) {
        String timelineId = "TL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String signature = stateMachineEngine.computeSignature(timelineId + "|" + caseId + "|" + eventType + "|" + actor);

        LocalDateTime now = LocalDateTime.now();
        CaseTimelineEntryEntity entity = new CaseTimelineEntryEntity();
        entity.setTimelineId(timelineId);
        entity.setCaseId(caseId);
        entity.setEventType(eventType);
        entity.setActor(actor);
        entity.setOldValue(oldVal);
        entity.setNewValue(newVal);
        entity.setNotes(notes);
        entity.setAuditSignature(signature);
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);

        return timelineRepository.save(entity);
    }

    private ComplianceCaseDto mapToDto(ComplianceCaseEntity entity) {
        int evidenceCount = (int) evidenceAttachmentRepository.countByCaseId(entity.getCaseId());
        int timelineCount = (int) timelineRepository.countByCaseId(entity.getCaseId());

        return new ComplianceCaseDto(
                entity.getCaseId(),
                entity.getCustomerId(),
                entity.getStatus(),
                entity.getAssignedOfficer(),
                entity.getPriority(),
                entity.getReason(),
                entity.getDecision(),
                entity.getDecisionNotes(),
                entity.getSarReference(),
                entity.getRegulatoryAgency() != null ? entity.getRegulatoryAgency() : "FINCEN",
                entity.getFilingStatus() != null ? entity.getFilingStatus() : "DRAFT",
                entity.getAuditSignature() != null ? entity.getAuditSignature() : "SIG-DEFAULT",
                evidenceCount,
                timelineCount,
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now(),
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }

    private EvidenceAttachmentDto mapEvidenceToDto(EvidenceAttachmentEntity entity) {
        return new EvidenceAttachmentDto(
                entity.getAttachmentId(),
                entity.getCaseId(),
                entity.getFileName(),
                entity.getFileType(),
                entity.getFileHashSha256(),
                entity.getFileSizeBytes(),
                entity.getStorageUri(),
                entity.getUploaderOfficerId(),
                entity.getDescription(),
                entity.getAuditSignature() != null ? entity.getAuditSignature() : "SIG-DEFAULT",
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now()
        );
    }

    private CaseTimelineEntryDto mapTimelineToDto(CaseTimelineEntryEntity entity) {
        return new CaseTimelineEntryDto(
                entity.getTimelineId(),
                entity.getCaseId(),
                entity.getEventType(),
                entity.getActor(),
                entity.getOldValue(),
                entity.getNewValue(),
                entity.getNotes(),
                entity.getAuditSignature() != null ? entity.getAuditSignature() : "SIG-DEFAULT",
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now()
        );
    }
}
