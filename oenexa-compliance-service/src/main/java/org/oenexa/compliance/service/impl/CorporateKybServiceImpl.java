package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.CorporateKybDto;
import org.oenexa.compliance.dto.CorporateKybRequest;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.repository.CorporateKybRepository;
import org.oenexa.compliance.service.CorporateKybService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CorporateKybServiceImpl implements CorporateKybService {

    private final CorporateKybRepository corporateKybRepository;

    @Override
    @Transactional
    public CorporateKybDto verifyBusiness(CorporateKybRequest request) {
        boolean regVerified = request.companyRegistrationNumber() != null && request.companyRegistrationNumber().trim().length() >= 5;
        boolean uboVerified = request.uboDetails() != null && !request.uboDetails().isBlank();
        boolean directorsVerified = request.verifyDirectors();

        ComplianceDecision decision = (regVerified && uboVerified && directorsVerified)
                ? ComplianceDecision.APPROVED
                : ComplianceDecision.PENDING_REVIEW;

        String risk = (decision == ComplianceDecision.APPROVED) ? "LOW" : "MEDIUM";

        CorporateKybEntity entity = corporateKybRepository.findByBusinessId(request.businessId())
                .orElseGet(() -> {
                    CorporateKybEntity newEntity = new CorporateKybEntity();
                    newEntity.setBusinessId(request.businessId());
                    return newEntity;
                });

        entity.setCompanyRegistrationNumber(request.companyRegistrationNumber());
        entity.setLegalName(request.legalName());
        entity.setJurisdiction(request.jurisdiction());
        entity.setRegistrationVerified(regVerified);
        entity.setUboIdentified(uboVerified);
        entity.setDirectorsVerified(directorsVerified);
        entity.setUboDetails(request.uboDetails());
        entity.setCorporateRiskRating(risk);
        entity.setDecision(decision);

        CorporateKybEntity saved = corporateKybRepository.save(entity);
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public CorporateKybDto getBusinessKyb(String businessId) {
        CorporateKybEntity entity = corporateKybRepository.findByBusinessId(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Corporate KYB not found for business: " + businessId));
        return mapToDto(entity);
    }

    private CorporateKybDto mapToDto(CorporateKybEntity entity) {
        return new CorporateKybDto(
                entity.getBusinessId(),
                entity.getCompanyRegistrationNumber(),
                entity.getLegalName(),
                entity.getJurisdiction(),
                entity.isRegistrationVerified(),
                entity.isUboIdentified(),
                entity.isDirectorsVerified(),
                entity.getUboDetails(),
                entity.getCorporateRiskRating(),
                entity.getDecision(),
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }
}
