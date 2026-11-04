package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.CaseActionRequest;
import org.oenexa.compliance.dto.ComplianceCaseDto;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.oenexa.compliance.repository.ComplianceCaseRepository;
import org.oenexa.compliance.service.CaseManagementService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class CaseManagementServiceImpl implements CaseManagementService {

    private final ComplianceCaseRepository complianceCaseRepository;

    @Override
    @Transactional
    public ComplianceCaseDto createCase(String customerId, String priority, String reason) {
        ComplianceCaseEntity entity = new ComplianceCaseEntity();
        entity.setCaseId("CASE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        entity.setCustomerId(customerId);
        entity.setStatus(ComplianceCaseStatus.OPEN);
        entity.setPriority(priority != null ? priority : "MEDIUM");
        entity.setReason(reason);

        ComplianceCaseEntity saved = complianceCaseRepository.save(entity);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public ComplianceCaseDto progressCase(CaseActionRequest request) {
        ComplianceCaseEntity entity = complianceCaseRepository.findByCaseId(request.caseId())
                .orElseThrow(() -> new ResourceNotFoundException("Compliance Case not found with id: " + request.caseId()));

        entity.setStatus(request.targetStatus());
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

        ComplianceCaseEntity updated = complianceCaseRepository.save(entity);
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

    private ComplianceCaseDto mapToDto(ComplianceCaseEntity entity) {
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
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now(),
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }
}
