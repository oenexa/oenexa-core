package org.oenexa.banking.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Set;

/**
 * Enforces the OENEXA Golden Rule compliance verification gate before approving
 * fiat beneficiary payouts (SEPA, SWIFT/Wire, ACH).
 */
@Service
public class BeneficiaryComplianceGateService {

    private static final Set<String> APPROVED_KYC_STATUSES = Set.of("APPROVED", "VERIFIED");

    @Value("${oenexa.banking.max-single-payout-usd:250000.00}")
    private BigDecimal maxSinglePayoutUsd = new BigDecimal("250000.00");

    public record PayoutComplianceRequest(
            String userId,
            String beneficiaryId,
            String kycStatus,
            boolean sanctionsCleared,
            boolean pepCleared,
            boolean amlCleared,
            BigDecimal amountUsd
    ) {}

    public record PayoutComplianceDecision(
            boolean approved,
            String reasonCode
    ) {}

    public PayoutComplianceDecision evaluatePayout(PayoutComplianceRequest request) {
        if (request == null || isBlank(request.userId()) || isBlank(request.beneficiaryId())) {
            return new PayoutComplianceDecision(false, "MISSING_PARTICIPANT_ID");
        }
        String kyc = request.kycStatus() != null ? request.kycStatus().trim().toUpperCase() : "";
        if (!APPROVED_KYC_STATUSES.contains(kyc)) {
            return new PayoutComplianceDecision(false, "KYC_APPROVAL_REQUIRED");
        }
        if (!request.sanctionsCleared()) {
            return new PayoutComplianceDecision(false, "SANCTIONS_BLOCKED");
        }
        if (!request.pepCleared()) {
            return new PayoutComplianceDecision(false, "PEP_ENHANCED_DUE_DILIGENCE_REQUIRED");
        }
        if (!request.amlCleared()) {
            return new PayoutComplianceDecision(false, "AML_REVIEW_REQUIRED");
        }
        if (request.amountUsd() == null || request.amountUsd().compareTo(BigDecimal.ZERO) <= 0) {
            return new PayoutComplianceDecision(false, "INVALID_PAYOUT_AMOUNT");
        }
        if (request.amountUsd().compareTo(maxSinglePayoutUsd) > 0) {
            return new PayoutComplianceDecision(false, "PAYOUT_LIMIT_EXCEEDED");
        }
        return new PayoutComplianceDecision(true, "APPROVED");
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
