package org.oenexa.identity.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.IdentityStatus;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.identity.dto.*;
import org.oenexa.identity.entity.*;
import org.oenexa.identity.kafka.producer.IdentityEventPublisher;
import org.oenexa.identity.repository.*;
import org.oenexa.identity.service.AddressService;
import org.oenexa.identity.service.BiometricVerificationService;
import org.oenexa.identity.service.IdentityDocumentService;
import org.oenexa.identity.service.IdentityManagementService;
import org.oenexa.identity.service.PersonalProfileService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class IdentityManagementServiceImpl implements IdentityManagementService {

    private final IdentityRepository identityRepository;
    private final IdentityGraphRepository identityGraphRepository;
    private final PersonalProfileService personalProfileService;
    private final AddressService addressService;
    private final IdentityDocumentService identityDocumentService;
    private final BiometricVerificationService biometricVerificationService;
    private final IdentityEventPublisher eventPublisher;

    @Override
    @Transactional
    public IdentityDto createIdentity(IdentityCreationRequest request) {
        String id = "ID-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        IdentityEntity entity = new IdentityEntity();
        entity.setIdentityId(id);
        entity.setCustomerId(request.customerId());
        entity.setIdentityNumber(request.identityNumber());
        entity.setIdentityType(request.identityType());
        entity.setCountryCode(request.countryCode().toUpperCase());
        entity.setVersionNumber(1);

        // Duplicate Detection and Identity Graph Correlation
        Optional<IdentityEntity> existingDup = identityRepository
                .findByIdentityNumberAndCountryCode(request.identityNumber(), request.countryCode().toUpperCase());

        if (existingDup.isPresent() && !existingDup.get().getCustomerId().equals(request.customerId())) {
            IdentityGraphEntity graphEdge = new IdentityGraphEntity();
            graphEdge.setEdgeId("EDGE-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            graphEdge.setSourceCustomerId(request.customerId());
            graphEdge.setTargetCustomerId(existingDup.get().getCustomerId());
            graphEdge.setRelationType("DUPLICATE_SUSPECT");
            graphEdge.setConfidenceScore(95);
            identityGraphRepository.save(graphEdge);

            entity.setRiskScore(850);
            entity.setConfidenceScore(15);
            entity.setIdentityStatus(IdentityStatus.REJECTED);
        } else {
            entity.setRiskScore(45);
            entity.setConfidenceScore(90);
            entity.setIdentityStatus(IdentityStatus.PENDING);
        }

        IdentityEntity saved = identityRepository.save(entity);

        eventPublisher.publish(
                EventTopics.TOPIC_IDENTITY_EVENTS,
                PlatformEvent.create("identity-service", request.customerId(), null, EventTopics.IDENTITY_CREATED, saved.getIdentityId())
        );

        if (saved.getIdentityStatus() == IdentityStatus.REJECTED) {
            eventPublisher.publish(
                    EventTopics.TOPIC_IDENTITY_EVENTS,
                    PlatformEvent.create("identity-service", request.customerId(), null, EventTopics.IDENTITY_REJECTED, "Duplicate identity detected")
            );
        }

        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public IdentityDto getIdentity(String identityId) {
        IdentityEntity entity = identityRepository.findByIdentityId(identityId)
                .orElseThrow(() -> new ResourceNotFoundException("Identity not found with ID: " + identityId));
        return mapToDto(entity);
    }

    @Override
    @Transactional
    public IdentityDto updateIdentity(String identityId, IdentityUpdateRequest request) {
        IdentityEntity entity = identityRepository.findByIdentityId(identityId)
                .orElseThrow(() -> new ResourceNotFoundException("Identity not found with ID: " + identityId));

        if (request.identityNumber() != null) {
            entity.setIdentityNumber(request.identityNumber());
        }
        if (request.identityType() != null) {
            entity.setIdentityType(request.identityType());
        }
        if (request.countryCode() != null) {
            entity.setCountryCode(request.countryCode().toUpperCase());
        }
        if (request.identityStatus() != null) {
            entity.setIdentityStatus(request.identityStatus());
        }

        entity.setVersionNumber(entity.getVersionNumber() + 1);
        IdentityEntity updated = identityRepository.save(entity);

        eventPublisher.publish(
                EventTopics.TOPIC_IDENTITY_EVENTS,
                PlatformEvent.create("identity-service", updated.getCustomerId(), null, EventTopics.IDENTITY_UPDATED, updated.getIdentityId())
        );

        if (updated.getIdentityStatus() == IdentityStatus.VERIFIED) {
            eventPublisher.publish(
                    EventTopics.TOPIC_IDENTITY_EVENTS,
                    PlatformEvent.create("identity-service", updated.getCustomerId(), null, EventTopics.IDENTITY_APPROVED, updated.getIdentityId())
            );
        } else if (updated.getIdentityStatus() == IdentityStatus.REJECTED) {
            eventPublisher.publish(
                    EventTopics.TOPIC_IDENTITY_EVENTS,
                    PlatformEvent.create("identity-service", updated.getCustomerId(), null, EventTopics.IDENTITY_REJECTED, updated.getIdentityId())
            );
        }

        return mapToDto(updated);
    }

    @Override
    @Transactional
    public void deleteIdentity(String identityId) {
        IdentityEntity entity = identityRepository.findByIdentityId(identityId)
                .orElseThrow(() -> new ResourceNotFoundException("Identity not found with ID: " + identityId));
        entity.setDeletedAt(LocalDateTime.now());
        entity.setIdentityStatus(IdentityStatus.SUSPENDED);
        identityRepository.save(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IdentityDto> getIdentitiesByCustomer(String customerId) {
        return identityRepository.findByCustomerId(customerId).stream()
                .filter(i -> i.getDeletedAt() == null)
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CustomerSummaryDto getCustomerSummary(String customerId) {
        PersonalProfileDto profile = personalProfileService.getProfile(customerId);
        List<IdentityDto> identities = getIdentitiesByCustomer(customerId);
        List<AddressDto> addresses = addressService.getAddressesByCustomer(customerId);
        List<IdentityDocumentDto> documents = identityDocumentService.getDocumentsByCustomer(customerId);
        List<BiometricVerificationDto> biometrics = biometricVerificationService.getVerificationsByCustomer(customerId);

        boolean isVerified = identities.stream().anyMatch(i -> i.identityStatus() == IdentityStatus.VERIFIED)
                && biometrics.stream().anyMatch(BiometricVerificationDto::faceMatchSuccess);

        String overallStatus = isVerified ? "VERIFIED" : "PENDING";
        int overallScore = 80;
        if (!identities.isEmpty()) {
            overallScore = identities.get(0).confidenceScore();
        }

        return new CustomerSummaryDto(
                customerId,
                profile,
                identities,
                addresses,
                documents,
                biometrics,
                overallScore,
                overallStatus
        );
    }

    private IdentityDto mapToDto(IdentityEntity entity) {
        return new IdentityDto(
                entity.getIdentityId(),
                entity.getCustomerId(),
                entity.getIdentityNumber(),
                entity.getIdentityType(),
                entity.getIdentityStatus(),
                entity.getCountryCode(),
                entity.getConfidenceScore(),
                entity.getRiskScore(),
                entity.getVersionNumber(),
                entity.getCreatedAt() != null ? entity.getCreatedAt() : LocalDateTime.now(),
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }
}
