package org.oenexa.compliance.service.helper;

import org.oenexa.compliance.dto.CorporateDocumentDto;
import org.oenexa.compliance.dto.CorporateKybDto;
import org.oenexa.compliance.dto.CorporateOfficerDto;
import org.oenexa.compliance.dto.CorporateShareholderDto;
import org.oenexa.compliance.dto.UboResolutionDto;
import org.oenexa.compliance.entity.CorporateDocumentEntity;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.entity.CorporateOfficerEntity;
import org.oenexa.compliance.entity.CorporateShareholderEntity;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Pure DTO mapper component for corporate KYB entities and sub-resources.
 */
@Component
public class CorporateKybMapper {

    public CorporateKybDto toDto(CorporateKybEntity entity, List<UboResolutionDto> ubos) {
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
                entity.getUpdatedAt(),
                entity.getTradeRegistryName(),
                entity.getTaxId(),
                entity.getBusinessType(),
                entity.getIndustryCategory(),
                entity.getRiskScore(),
                entity.getDecisionReason(),
                entity.getAuditSignature(),
                ubos
        );
    }

    public CorporateOfficerDto toOfficerDto(CorporateOfficerEntity entity) {
        return new CorporateOfficerDto(
                entity.getOfficerId(),
                entity.getBusinessId(),
                entity.getName(),
                entity.getRole(),
                entity.getDateOfBirth(),
                entity.getNationality(),
                entity.getResidenceCountry(),
                entity.getIdentificationType(),
                entity.getIdentificationNumber(),
                entity.isPep(),
                entity.isSanctionListed(),
                entity.isDisqualified(),
                entity.getVerificationStatus(),
                entity.getVerifiedAt()
        );
    }

    public CorporateShareholderDto toShareholderDto(CorporateShareholderEntity entity) {
        return new CorporateShareholderDto(
                entity.getShareholderId(),
                entity.getBusinessId(),
                entity.getOwnerEntityId(),
                entity.getOwnerName(),
                entity.getOwnerType(),
                entity.getDirectPercentage(),
                entity.getVotingRightsPercentage(),
                entity.getShareClass(),
                entity.isNominee(),
                entity.getJurisdiction(),
                entity.isPep(),
                entity.isSanctionListed()
        );
    }

    public CorporateDocumentDto toDocumentDto(CorporateDocumentEntity entity) {
        return new CorporateDocumentDto(
                entity.getDocumentId(),
                entity.getBusinessId(),
                entity.getDocumentType(),
                entity.getDocumentReference(),
                entity.getFileName(),
                entity.getIssuingAuthority(),
                entity.getIssuingCountry(),
                entity.getIssueDate(),
                entity.getExpiryDate(),
                entity.getVerificationStatus(),
                entity.getRejectionReason()
        );
    }
}
