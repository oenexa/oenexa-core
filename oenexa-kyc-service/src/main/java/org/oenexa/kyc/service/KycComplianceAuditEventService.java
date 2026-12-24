package org.oenexa.kyc.service;

import org.oenexa.common.util.CryptoUtils;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

/**
 * Generates tamper-evident SHA3-256 signed compliance audit records for every
 * KYC/KYB tier approval, rejection, or escalation decision.
 */
@Service
public class KycComplianceAuditEventService {

    public record SignedKycAuditEvent(
            String auditEventId,
            UUID customerId,
            String kycTier,
            String decision,
            String reviewerId,
            String reasonCode,
            String sha3SignatureDigest,
            Instant recordedAt
    ) {}

    public SignedKycAuditEvent recordDecision(
            UUID customerId,
            String kycTier,
            String decision,
            String reviewerId,
            String reasonCode
    ) {
        if (customerId == null || isBlank(kycTier) || isBlank(decision) || isBlank(reviewerId)) {
            throw new IllegalArgumentException("customerId, kycTier, decision, and reviewerId are required");
        }
        String eventId = "kyc_aud_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        String tier = kycTier.trim().toUpperCase();
        String dec = decision.trim().toUpperCase();
        String reviewer = reviewerId.trim();
        String reason = reasonCode != null ? reasonCode.trim() : "";
        Instant now = Instant.now();

        String canonical = eventId + "|" + customerId + "|" + tier + "|" + dec + "|" + reviewer + "|" + reason + "|" + now.toEpochMilli();
        String digest = CryptoUtils.sha3_256(canonical);
        return new SignedKycAuditEvent(eventId, customerId, tier, dec, reviewer, reason, digest, now);
    }

    public boolean verifyDecisionDigest(SignedKycAuditEvent event) {
        if (event == null || event.customerId() == null || event.recordedAt() == null || event.sha3SignatureDigest() == null) {
            return false;
        }
        String canonical = event.auditEventId() + "|" + event.customerId() + "|" + event.kycTier() + "|"
                + event.decision() + "|" + event.reviewerId() + "|" + (event.reasonCode() != null ? event.reasonCode() : "")
                + "|" + event.recordedAt().toEpochMilli();
        String expected = CryptoUtils.sha3_256(canonical);
        return CryptoUtils.constantTimeEquals(expected, event.sha3SignatureDigest());
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
