package org.oenexa.compliance.service.impl;

import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.compliance.dto.CorporateDocumentDto;
import org.oenexa.compliance.dto.CorporateKybDto;
import org.oenexa.compliance.dto.CorporateKybRequest;
import org.oenexa.compliance.dto.CorporateOfficerDto;
import org.oenexa.compliance.dto.CorporateShareholderDto;
import org.oenexa.compliance.dto.CorporateTreeSummaryDto;
import org.oenexa.compliance.dto.UboResolutionDto;
import org.oenexa.compliance.entity.CorporateDocumentEntity;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.entity.CorporateOfficerEntity;
import org.oenexa.compliance.entity.CorporateShareholderEntity;
import org.oenexa.compliance.kafka.KybEventPublisher;
import org.oenexa.compliance.repository.CorporateDocumentRepository;
import org.oenexa.compliance.repository.CorporateKybRepository;
import org.oenexa.compliance.repository.CorporateOfficerRepository;
import org.oenexa.compliance.repository.CorporateShareholderRepository;
import org.oenexa.compliance.service.CorporateKybService;
import org.oenexa.compliance.service.CorporateRiskEngine;
import org.oenexa.compliance.service.UboTraversalEngine;
import org.oenexa.compliance.service.helper.ComplianceAuditSigner;
import org.oenexa.compliance.service.helper.CorporateKybMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CorporateKybServiceImpl implements CorporateKybService {

    private final CorporateKybRepository corporateKybRepository;
    private final CorporateShareholderRepository shareholderRepository;
    private final CorporateOfficerRepository officerRepository;
    private final CorporateDocumentRepository documentRepository;
    private final UboTraversalEngine uboTraversalEngine;
    private final CorporateRiskEngine corporateRiskEngine;
    private final KybEventPublisher eventPublisher;
    private final CorporateKybMapper mapper;
    private final ComplianceAuditSigner auditSigner;

    public CorporateKybServiceImpl(
            CorporateKybRepository corporateKybRepository,
            CorporateShareholderRepository shareholderRepository,
            CorporateOfficerRepository officerRepository,
            CorporateDocumentRepository documentRepository,
            UboTraversalEngine uboTraversalEngine,
            CorporateRiskEngine corporateRiskEngine,
            KybEventPublisher eventPublisher) {
        this(corporateKybRepository, shareholderRepository, officerRepository, documentRepository,
                uboTraversalEngine, corporateRiskEngine, eventPublisher, new CorporateKybMapper(), new ComplianceAuditSigner());
    }

    @Autowired
    public CorporateKybServiceImpl(
            CorporateKybRepository corporateKybRepository,
            CorporateShareholderRepository shareholderRepository,
            CorporateOfficerRepository officerRepository,
            CorporateDocumentRepository documentRepository,
            UboTraversalEngine uboTraversalEngine,
            CorporateRiskEngine corporateRiskEngine,
            KybEventPublisher eventPublisher,
            CorporateKybMapper mapper,
            ComplianceAuditSigner auditSigner) {
        this.corporateKybRepository = corporateKybRepository;
        this.shareholderRepository = shareholderRepository;
        this.officerRepository = officerRepository;
        this.documentRepository = documentRepository;
        this.uboTraversalEngine = uboTraversalEngine;
        this.corporateRiskEngine = corporateRiskEngine;
        this.eventPublisher = eventPublisher;
        this.mapper = mapper;
        this.auditSigner = auditSigner;
    }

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
        int riskScore = (decision == ComplianceDecision.APPROVED) ? 100 : 350;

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
        entity.setRiskScore(riskScore);
        entity.setDecision(decision);
        entity.setAuditSignature(computeHmacSignature(request.businessId() + ":" + decision.name() + ":" + riskScore));

        CorporateKybEntity saved = corporateKybRepository.save(entity);
        return mapToDto(saved, List.of());
    }

    @Override
    @Transactional
    public CorporateKybDto onboardBusiness(CorporateKybRequest request) {
        CorporateKybEntity entity = corporateKybRepository.findByBusinessId(request.businessId())
                .orElseGet(() -> {
                    CorporateKybEntity newEntity = new CorporateKybEntity();
                    newEntity.setBusinessId(request.businessId());
                    return newEntity;
                });

        entity.setCompanyRegistrationNumber(request.companyRegistrationNumber());
        entity.setLegalName(request.legalName());
        entity.setJurisdiction(request.jurisdiction());
        entity.setTradeRegistryName(request.tradeRegistryName());
        entity.setTaxId(request.taxId());
        entity.setRegisteredAddress(request.registeredAddress());
        entity.setBusinessType(request.businessType());
        entity.setIndustryCategory(request.industryCategory());
        boolean regVerified = request.companyRegistrationNumber() != null && request.companyRegistrationNumber().trim().length() >= 5;
        entity.setRegistrationVerified(regVerified);
        entity.setUboDetails(request.uboDetails());

        CorporateKybEntity saved = corporateKybRepository.save(entity);

        // Run full risk evaluation
        return evaluateBusinessDecision(saved.getBusinessId());
    }

    @Override
    @Transactional(readOnly = true)
    public CorporateKybDto getBusinessKyb(String businessId) {
        CorporateKybEntity entity = corporateKybRepository.findByBusinessId(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Corporate KYB not found for business: " + businessId));
        return mapToDto(entity, List.of());
    }

    @Override
    @Transactional
    public CorporateTreeSummaryDto traverseCorporateTree(String businessId) {
        CorporateKybEntity entity = corporateKybRepository.findByBusinessId(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Corporate KYB not found for business: " + businessId));

        Map<String, List<CorporateShareholderEntity>> graph = loadShareholderGraph();
        List<CorporateOfficerEntity> officers = officerRepository.findByBusinessId(businessId);

        UboTraversalEngine.TraversalResult result = uboTraversalEngine.resolveUbos(businessId, graph, officers);

        // Update entity UBO flag
        boolean uboFound = !result.ubos().isEmpty();
        entity.setUboIdentified(uboFound);
        corporateKybRepository.save(entity);

        // Publish event if UBO identified
        if (uboFound) {
            PlatformEvent event = PlatformEvent.create(
                    "compliance-service",
                    businessId,
                    UUID.randomUUID().toString(),
                    "compliance.ubo.identified",
                    Map.of("businessId", businessId, "ubosCount", result.ubos().size(), "ubos", result.ubos())
            );
            eventPublisher.publishUboIdentified(event);
        }

        List<CorporateOfficerDto> officerDtos = new ArrayList<>();
        for (CorporateOfficerEntity o : officers) {
            officerDtos.add(mapper.toOfficerDto(o));
        }

        List<CorporateShareholderEntity> directShareholders = shareholderRepository.findByBusinessId(businessId);
        List<CorporateShareholderDto> shareholderDtos = new ArrayList<>();
        for (CorporateShareholderEntity s : directShareholders) {
            shareholderDtos.add(mapper.toShareholderDto(s));
        }

        return new CorporateTreeSummaryDto(
                businessId,
                entity.getLegalName(),
                entity.getJurisdiction(),
                result.maxTierDepth(),
                directShareholders.size(),
                officers.size(),
                result.circularOwnershipDetected(),
                result.ubos(),
                officerDtos,
                shareholderDtos
        );
    }

    @Override
    @Transactional
    public CorporateOfficerDto addOfficer(CorporateOfficerDto dto) {
        CorporateOfficerEntity entity = new CorporateOfficerEntity();
        entity.setOfficerId(dto.officerId() != null ? dto.officerId() : "OFF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        entity.setBusinessId(dto.businessId());
        entity.setName(dto.name());
        entity.setRole(dto.role());
        entity.setDateOfBirth(dto.dateOfBirth());
        entity.setNationality(dto.nationality());
        entity.setResidenceCountry(dto.residenceCountry());
        entity.setIdentificationType(dto.identificationType());
        entity.setIdentificationNumber(dto.identificationNumber());
        entity.setPep(dto.isPep());
        entity.setSanctionListed(dto.isSanctionListed());
        entity.setDisqualified(dto.isDisqualified());
        entity.setVerificationStatus(dto.verificationStatus() != null ? dto.verificationStatus() : "VERIFIED");
        entity.setVerifiedAt(LocalDateTime.now());

        CorporateOfficerEntity saved = officerRepository.save(entity);
        return mapper.toOfficerDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorporateOfficerDto> getOfficers(String businessId) {
        List<CorporateOfficerEntity> list = officerRepository.findByBusinessId(businessId);
        List<CorporateOfficerDto> dtos = new ArrayList<>();
        for (CorporateOfficerEntity e : list) {
            dtos.add(mapper.toOfficerDto(e));
        }
        return dtos;
    }

    @Override
    @Transactional
    public CorporateShareholderDto addShareholder(CorporateShareholderDto dto) {
        CorporateShareholderEntity entity = new CorporateShareholderEntity();
        entity.setShareholderId(dto.shareholderId() != null ? dto.shareholderId() : "SH-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        entity.setBusinessId(dto.businessId());
        entity.setOwnerEntityId(dto.ownerEntityId());
        entity.setOwnerName(dto.ownerName());
        entity.setOwnerType(dto.ownerType());
        entity.setDirectPercentage(dto.directPercentage());
        entity.setVotingRightsPercentage(dto.votingRightsPercentage() != null ? dto.votingRightsPercentage() : dto.directPercentage());
        entity.setShareClass(dto.shareClass() != null ? dto.shareClass() : "ORDINARY");
        entity.setNominee(dto.isNominee());
        entity.setJurisdiction(dto.jurisdiction());
        entity.setPep(dto.isPep());
        entity.setSanctionListed(dto.isSanctionListed());

        CorporateShareholderEntity saved = shareholderRepository.save(entity);
        return mapper.toShareholderDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorporateShareholderDto> getShareholders(String businessId) {
        List<CorporateShareholderEntity> list = shareholderRepository.findByBusinessId(businessId);
        List<CorporateShareholderDto> dtos = new ArrayList<>();
        for (CorporateShareholderEntity s : list) {
            dtos.add(mapper.toShareholderDto(s));
        }
        return dtos;
    }

    @Override
    @Transactional
    public CorporateDocumentDto addDocument(CorporateDocumentDto dto) {
        CorporateDocumentEntity entity = new CorporateDocumentEntity();
        entity.setDocumentId(dto.documentId() != null ? dto.documentId() : "DOC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        entity.setBusinessId(dto.businessId());
        entity.setDocumentType(dto.documentType());
        entity.setDocumentReference(dto.documentReference());
        entity.setFileName(dto.fileName() != null ? dto.fileName() : dto.documentType() + ".pdf");
        entity.setIssuingAuthority(dto.issuingAuthority());
        entity.setIssuingCountry(dto.issuingCountry());
        entity.setIssueDate(dto.issueDate());
        entity.setExpiryDate(dto.expiryDate());
        entity.setVerificationStatus(dto.verificationStatus() != null ? dto.verificationStatus() : "VERIFIED");
        entity.setRejectionReason(dto.rejectionReason());

        CorporateDocumentEntity saved = documentRepository.save(entity);
        return mapper.toDocumentDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorporateDocumentDto> getDocuments(String businessId) {
        List<CorporateDocumentEntity> list = documentRepository.findByBusinessId(businessId);
        List<CorporateDocumentDto> dtos = new ArrayList<>();
        for (CorporateDocumentEntity d : list) {
            dtos.add(mapper.toDocumentDto(d));
        }
        return dtos;
    }

    @Override
    @Transactional
    public CorporateKybDto evaluateBusinessDecision(String businessId) {
        CorporateKybEntity entity = corporateKybRepository.findByBusinessId(businessId)
                .orElseThrow(() -> new ResourceNotFoundException("Corporate KYB not found for business: " + businessId));

        Map<String, List<CorporateShareholderEntity>> graph = loadShareholderGraph();
        List<CorporateOfficerEntity> officers = officerRepository.findByBusinessId(businessId);
        List<CorporateDocumentEntity> documents = documentRepository.findByBusinessId(businessId);

        UboTraversalEngine.TraversalResult traversalResult = uboTraversalEngine.resolveUbos(businessId, graph, officers);
        CorporateRiskEngine.RiskEvaluation riskEval = corporateRiskEngine.evaluate(entity, traversalResult.ubos(), officers, documents, traversalResult);

        entity.setDecision(riskEval.decision());
        entity.setCorporateRiskRating(riskEval.riskRating());
        entity.setRiskScore(riskEval.riskScore());
        entity.setDecisionReason(riskEval.decisionReason());
        entity.setUboIdentified(!traversalResult.ubos().isEmpty());
        entity.setDirectorsVerified(!officers.isEmpty());
        entity.setDocumentsVerified(!documents.isEmpty());
        entity.setAuditSignature(computeHmacSignature(businessId + ":" + riskEval.decision().name() + ":" + riskEval.riskScore()));

        CorporateKybEntity saved = corporateKybRepository.save(entity);

        // Publish event
        String eventType = (riskEval.decision() == ComplianceDecision.APPROVED) ? "compliance.kyb.verified" : "compliance.kyb.rejected";
        PlatformEvent event = PlatformEvent.create(
                "compliance-service",
                businessId,
                UUID.randomUUID().toString(),
                eventType,
                Map.of(
                        "businessId", businessId,
                        "legalName", entity.getLegalName(),
                        "decision", riskEval.decision().name(),
                        "riskRating", riskEval.riskRating(),
                        "riskScore", riskEval.riskScore(),
                        "reason", riskEval.decisionReason()
                )
        );
        if (riskEval.decision() == ComplianceDecision.APPROVED) {
            eventPublisher.publishKybVerified(event);
        } else if (riskEval.decision() == ComplianceDecision.REJECTED) {
            eventPublisher.publishKybRejected(event);
        }

        return mapToDto(saved, traversalResult.ubos());
    }

    private Map<String, List<CorporateShareholderEntity>> loadShareholderGraph() {
        Map<String, List<CorporateShareholderEntity>> graph = new HashMap<>();
        List<CorporateShareholderEntity> all = shareholderRepository.findAll();
        for (CorporateShareholderEntity s : all) {
            graph.computeIfAbsent(s.getBusinessId(), k -> new ArrayList<>()).add(s);
        }
        return graph;
    }

    private CorporateKybDto mapToDto(CorporateKybEntity entity, List<UboResolutionDto> ubos) {
        return mapper.toDto(entity, ubos);
    }

    public String computeHmacSignature(String payload, String algorithm) {
        return auditSigner.sign(payload, algorithm);
    }

    private String computeHmacSignature(String payload) {
        return computeHmacSignature(payload, "HmacSHA256");
    }
}
