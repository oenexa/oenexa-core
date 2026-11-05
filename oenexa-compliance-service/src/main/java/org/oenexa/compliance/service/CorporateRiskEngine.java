package org.oenexa.compliance.service;

import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.compliance.dto.CorporateShareholderDto;
import org.oenexa.compliance.dto.UboResolutionDto;
import org.oenexa.compliance.entity.CorporateDocumentEntity;
import org.oenexa.compliance.entity.CorporateKybEntity;
import org.oenexa.compliance.entity.CorporateOfficerEntity;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;

@Component
public class CorporateRiskEngine {

    public static final Set<String> SANCTIONED_JURISDICTIONS = Set.of(
            "IR", "KP", "SY", "CU", "RU"
    );

    public record RiskEvaluation(
            int riskScore,
            String riskRating,
            ComplianceDecision decision,
            String decisionReason
    ) {}

    public RiskEvaluation evaluate(
            CorporateKybEntity entity,
            List<UboResolutionDto> ubos,
            List<CorporateOfficerEntity> officers,
            List<CorporateDocumentEntity> documents,
            UboTraversalEngine.TraversalResult traversalResult
    ) {
        String jurisdiction = (entity != null && entity.getJurisdiction() != null)
                ? entity.getJurisdiction().toUpperCase().trim()
                : "";

        // 1. Sanctions Check on Jurisdiction
        if (SANCTIONED_JURISDICTIONS.contains(jurisdiction)) {
            return new RiskEvaluation(
                    950,
                    "CRITICAL",
                    ComplianceDecision.REJECTED,
                    "Company registered in comprehensively sanctioned jurisdiction: " + jurisdiction
            );
        }

        List<CorporateOfficerEntity> safeOfficers = officers != null ? officers : List.of();
        List<UboResolutionDto> safeUbos = ubos != null ? ubos : List.of();
        List<CorporateDocumentEntity> safeDocuments = documents != null ? documents : List.of();
        List<CorporateShareholderDto> safeShareholders = (traversalResult != null && traversalResult.directShareholders() != null)
                ? traversalResult.directShareholders()
                : List.of();
        boolean circular = traversalResult != null && traversalResult.circularOwnershipDetected();
        int maxDepth = traversalResult != null ? traversalResult.maxTierDepth() : 1;

        // 2. Sanctions Check on Officers
        for (CorporateOfficerEntity officer : safeOfficers) {
            if (officer.isSanctionListed()) {
                return new RiskEvaluation(
                        1000,
                        "CRITICAL",
                        ComplianceDecision.REJECTED,
                        "Corporate officer is designated on international sanctions list: " + officer.getName()
                );
            }
            if (officer.isDisqualified()) {
                return new RiskEvaluation(
                        900,
                        "CRITICAL",
                        ComplianceDecision.REJECTED,
                        "Disqualified director listed in corporate governance: " + officer.getName()
                );
            }
        }

        // 3. Sanctions Check on UBOs
        for (UboResolutionDto ubo : safeUbos) {
            if (ubo.isSanctionListed()) {
                return new RiskEvaluation(
                        1000,
                        "CRITICAL",
                        ComplianceDecision.REJECTED,
                        "Ultimate Beneficial Owner is designated on international sanctions list: " + ubo.name()
                );
            }
        }

        // 4. Base Risk Computation
        int score = 100;
        boolean hasPep = false;
        boolean hasNominee = false;

        for (CorporateOfficerEntity officer : safeOfficers) {
            if (officer.isPep()) {
                hasPep = true;
                score += 250;
            }
        }

        for (UboResolutionDto ubo : safeUbos) {
            if (ubo.isPep()) {
                hasPep = true;
                score += 250;
            }
        }

        for (CorporateShareholderDto s : safeShareholders) {
            if (s.isNominee()) {
                hasNominee = true;
                score += 200;
            }
        }

        if (circular) {
            score += 300;
        }

        if (maxDepth > 3) {
            score += 150;
        }

        // 5. Registration Format Validation
        String regNumber = entity != null ? entity.getCompanyRegistrationNumber() : null;
        boolean validReg = regNumber != null && regNumber.trim().length() >= 5;

        // 6. Check constitutional documents
        boolean docsVerified = false;
        for (CorporateDocumentEntity doc : safeDocuments) {
            if ("VERIFIED".equalsIgnoreCase(doc.getVerificationStatus())) {
                String docType = doc.getDocumentType();
                if ("CERTIFICATE_OF_INCORPORATION".equalsIgnoreCase(docType)
                        || "ARTICLES_OF_ASSOCIATION".equalsIgnoreCase(docType)) {
                    docsVerified = true;
                }
            }
        }

        boolean uboPresent = !safeUbos.isEmpty();
        boolean officersPresent = !safeOfficers.isEmpty();

        // 7. Determine Final Decision & Rating
        if (score >= 800 || circular) {
            return new RiskEvaluation(
                    Math.min(score, 900),
                    "HIGH",
                    ComplianceDecision.RESTRICTED,
                    "High corporate risk: Complex/circular ownership structure or nominee shareholders require enhanced compliance review."
            );
        }

        if (hasPep) {
            return new RiskEvaluation(
                    Math.min(score, 750),
                    "HIGH",
                    ComplianceDecision.RESTRICTED,
                    "PEP Exposure: Senior officer or UBO is a Politically Exposed Person; Enhanced Due Diligence (EDD) mandated."
            );
        }

        if (!validReg || !uboPresent || !officersPresent) {
            return new RiskEvaluation(
                    Math.max(score, 350),
                    "MEDIUM",
                    ComplianceDecision.PENDING_REVIEW,
                    "Pending documentation or UBO/officer verification."
            );
        }

        return new RiskEvaluation(
                score,
                "LOW",
                ComplianceDecision.APPROVED,
                "Corporate entity satisfies all verification and risk thresholds."
        );
    }
}
