package org.oenexa.compliance.service;

import org.oenexa.common.constant.ComplianceCaseStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.EnumSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;

@Component
public class CaseStateMachineEngine {

    private static final String DEFAULT_SECRET = "OENEXA-BANKING-CASE-MANAGEMENT-SECRET-KEY-2026";

    private static final Map<ComplianceCaseStatus, Set<ComplianceCaseStatus>> ALLOWED_TRANSITIONS = Map.of(
            ComplianceCaseStatus.OPEN, EnumSet.of(ComplianceCaseStatus.OPEN, ComplianceCaseStatus.ASSIGNED),
            ComplianceCaseStatus.ASSIGNED, EnumSet.of(ComplianceCaseStatus.ASSIGNED, ComplianceCaseStatus.INVESTIGATING, ComplianceCaseStatus.OPEN),
            ComplianceCaseStatus.INVESTIGATING, EnumSet.of(ComplianceCaseStatus.INVESTIGATING, ComplianceCaseStatus.ESCALATED, ComplianceCaseStatus.REVIEW, ComplianceCaseStatus.DECISION),
            ComplianceCaseStatus.ESCALATED, EnumSet.of(ComplianceCaseStatus.ESCALATED, ComplianceCaseStatus.REVIEW, ComplianceCaseStatus.INVESTIGATING),
            ComplianceCaseStatus.REVIEW, EnumSet.of(ComplianceCaseStatus.REVIEW, ComplianceCaseStatus.DECISION, ComplianceCaseStatus.INVESTIGATING),
            ComplianceCaseStatus.DECISION, EnumSet.of(ComplianceCaseStatus.DECISION, ComplianceCaseStatus.CLOSED, ComplianceCaseStatus.REVIEW),
            ComplianceCaseStatus.CLOSED, EnumSet.of(ComplianceCaseStatus.CLOSED, ComplianceCaseStatus.INVESTIGATING)
    );

    public boolean isValidTransition(ComplianceCaseStatus current, ComplianceCaseStatus target) {
        if (current == null || target == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.get(current).contains(target);
    }

    public void validateTransition(ComplianceCaseStatus current, ComplianceCaseStatus target) {
        if (!isValidTransition(current, target)) {
            throw new IllegalStateException(String.format("Invalid case status transition from %s to %s", current, target));
        }
    }

    public String computeSignature(String payload, String algorithm) {
        String algo = (algorithm != null && !algorithm.isBlank()) ? algorithm : "HmacSHA256";
        try {
            Mac mac = Mac.getInstance(algo);
            SecretKeySpec key = new SecretKeySpec(DEFAULT_SECRET.getBytes(StandardCharsets.UTF_8), algo);
            mac.init(key);
            byte[] bytes = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception e) {
            return "SIG-CASE-FALLBACK-" + Math.abs(payload.hashCode());
        }
    }

    public String computeSignature(String payload) {
        return computeSignature(payload, "HmacSHA256");
    }
}
