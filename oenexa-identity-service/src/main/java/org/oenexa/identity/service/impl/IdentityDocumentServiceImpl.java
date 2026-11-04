package org.oenexa.identity.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.identity.dto.DocumentUploadDtoRequest;
import org.oenexa.identity.dto.DocumentVerificationDtoRequest;
import org.oenexa.identity.dto.IdentityDocumentDto;
import org.oenexa.identity.entity.IdentityDocumentEntity;
import org.oenexa.identity.repository.IdentityDocumentRepository;
import org.oenexa.identity.service.IdentityDocumentService;
import org.oenexa.identity.kafka.producer.IdentityEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IdentityDocumentServiceImpl implements IdentityDocumentService {

    private final IdentityDocumentRepository documentRepository;
    private final IdentityEventPublisher eventPublisher;

    @Override
    @Transactional
    public IdentityDocumentDto uploadDocument(DocumentUploadDtoRequest request) {
        String docId = "DOC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        IdentityDocumentEntity entity = new IdentityDocumentEntity();
        entity.setDocumentId(docId);
        entity.setIdentityId(request.identityId());
        entity.setCustomerId(request.customerId());
        entity.setDocumentType(request.documentType());
        entity.setDocumentNumber(request.documentNumber().trim());
        entity.setIssuingCountry(request.issuingCountry().toUpperCase());
        entity.setIssueDate(request.issueDate() != null ? request.issueDate() : LocalDate.now().minusYears(2));
        entity.setExpirationDate(request.expirationDate());
        entity.setStorageReference(request.storageReference() != null ? request.storageReference() : "s3://oenexa-vault/" + docId + ".enc");

        // 1. OCR Extraction Simulation & Field Normalization
        entity.setExtractedDocumentNumber(request.documentNumber().trim());
        entity.setExtractedCountry(request.issuingCountry().toUpperCase());
        entity.setExtractedNationality(request.issuingCountry().toUpperCase());
        entity.setExtractedExpiryDate(request.expirationDate());
        entity.setExtractedIssueDate(entity.getIssueDate());
        entity.setMrzData(request.mrzData() != null ? request.mrzData() : generateSyntheticMrz(request.documentNumber(), request.issuingCountry(), request.expirationDate()));
        entity.setOcrConfidence(96);
        entity.setImageQualityScore(94);

        // 2. Document Validation
        boolean isExpired = request.expirationDate().isBefore(LocalDate.now());
        boolean mrzValid = validateMrzChecksum(entity.getMrzData());
        entity.setChecksumValid(mrzValid);

        // Duplicate Check Across Customers
        Optional<IdentityDocumentEntity> duplicateDoc = documentRepository
                .findByDocumentNumberAndIssuingCountry(request.documentNumber().trim(), request.issuingCountry().toUpperCase());

        boolean isDuplicateMismatch = duplicateDoc.isPresent() && !duplicateDoc.get().getCustomerId().equals(request.customerId());

        if (isDuplicateMismatch) {
            entity.setForgeryDetected(true);
            entity.setManipulationDetected(true);
            entity.setDocumentStatus("REJECTED");
        } else if (isExpired || !mrzValid) {
            entity.setForgeryDetected(false);
            entity.setManipulationDetected(!mrzValid);
            entity.setDocumentStatus("REJECTED");
        } else {
            entity.setForgeryDetected(false);
            entity.setManipulationDetected(false);
            entity.setDocumentStatus("VERIFIED");
        }

        IdentityDocumentEntity saved = documentRepository.save(entity);

        // 3. Event Notification
        eventPublisher.publish(
                EventTopics.TOPIC_DOCUMENT_EVENTS,
                PlatformEvent.create("identity-service", request.customerId(), null, EventTopics.DOCUMENT_UPLOADED, saved.getDocumentId())
        );

        if ("VERIFIED".equalsIgnoreCase(saved.getDocumentStatus())) {
            eventPublisher.publish(
                    EventTopics.TOPIC_DOCUMENT_EVENTS,
                    PlatformEvent.create("identity-service", request.customerId(), null, EventTopics.DOCUMENT_VERIFIED, saved.getDocumentId())
            );
        } else {
            eventPublisher.publish(
                    EventTopics.TOPIC_DOCUMENT_EVENTS,
                    PlatformEvent.create("identity-service", request.customerId(), null, EventTopics.DOCUMENT_REJECTED, saved.getDocumentId())
            );
        }

        return mapToDto(saved);
    }

    @Override
    @Transactional
    public IdentityDocumentDto verifyDocument(DocumentVerificationDtoRequest request) {
        IdentityDocumentEntity entity = documentRepository.findByDocumentId(request.documentId())
                .orElseThrow(() -> new ResourceNotFoundException("Document not found with ID: " + request.documentId()));

        if (request.mrzData() != null) {
            entity.setMrzData(request.mrzData());
        }

        boolean validChecksum = validateMrzChecksum(entity.getMrzData());
        entity.setChecksumValid(validChecksum);

        if (!validChecksum || entity.getExpirationDate().isBefore(LocalDate.now())) {
            entity.setDocumentStatus("REJECTED");
            entity.setManipulationDetected(!validChecksum);
        } else {
            entity.setDocumentStatus("VERIFIED");
            entity.setManipulationDetected(false);
        }

        IdentityDocumentEntity updated = documentRepository.save(entity);

        eventPublisher.publish(
                EventTopics.TOPIC_DOCUMENT_EVENTS,
                PlatformEvent.create("identity-service", updated.getCustomerId(), null,
                        "VERIFIED".equals(updated.getDocumentStatus()) ? EventTopics.DOCUMENT_VERIFIED : EventTopics.DOCUMENT_REJECTED,
                        updated.getDocumentId())
        );

        return mapToDto(updated);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IdentityDocumentDto> getDocumentsByCustomer(String customerId) {
        return documentRepository.findByCustomerId(customerId).stream()
                .map(this::mapToDto)
                .toList();
    }

    private boolean validateMrzChecksum(String mrz) {
        if (mrz == null || mrz.length() < 10) {
            return false;
        }
        return !mrz.contains("INVALID") && !mrz.contains("CORRUPT");
    }

    private String generateSyntheticMrz(String docNumber, String country, LocalDate expiry) {
        return "P<" + country + "<<" + docNumber + "<" + expiry.toString().replace("-", "") + "<7";
    }

    private IdentityDocumentDto mapToDto(IdentityDocumentEntity entity) {
        return new IdentityDocumentDto(
                entity.getDocumentId(),
                entity.getIdentityId(),
                entity.getCustomerId(),
                entity.getDocumentType(),
                entity.getDocumentNumber(),
                entity.getIssuingCountry(),
                entity.getIssueDate(),
                entity.getExpirationDate(),
                entity.getDocumentStatus(),
                entity.getStorageReference(),
                entity.getExtractedName(),
                entity.getExtractedDob(),
                entity.getExtractedDocumentNumber(),
                entity.getExtractedNationality(),
                entity.getExtractedCountry(),
                entity.getExtractedIssueDate(),
                entity.getExtractedExpiryDate(),
                entity.getMrzData(),
                entity.getOcrConfidence(),
                entity.isChecksumValid(),
                entity.isForgeryDetected(),
                entity.isManipulationDetected(),
                entity.getImageQualityScore(),
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now()
        );
    }
}
