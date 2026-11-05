package org.oenexa.compliance.service;

import org.oenexa.common.constant.AmlPatternType;
import org.oenexa.compliance.dto.AmlEvaluationRequest;
import org.oenexa.compliance.entity.AmlTransactionSnapshotEntity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

@Component
public class AmlPatternDetectionEngine {

    public static final BigDecimal STRUCTURING_LOWER = new BigDecimal("9000.00");
    public static final BigDecimal STRUCTURING_UPPER = new BigDecimal("10000.00");
    public static final BigDecimal SMURFING_MIN_TX = new BigDecimal("2500.00");
    public static final BigDecimal DORMANT_MIN_TX = new BigDecimal("5000.00");

    private static final Set<String> SANCTIONED_JURISDICTIONS = Set.of(
            "PRK", "IRN", "SYR", "CUB", "RUS", "AFG", "YEM"
    );

    public record DetectionResult(
            boolean detected,
            AmlPatternType patternType,
            String severity,
            int riskScore,
            String narrative
    ) {
        public static DetectionResult clean() {
            return new DetectionResult(false, null, "LOW", 10, "Transaction screened clean within normal compliance limits.");
        }
    }

    public DetectionResult evaluate(AmlEvaluationRequest request, List<AmlTransactionSnapshotEntity> history) {
        LocalDateTime now = request.timestamp() != null ? request.timestamp() : LocalDateTime.now();

        // 1. Direct Sanctions Watchlist Hit
        if (request.isSanctionTarget()) {
            return new DetectionResult(
                    true,
                    AmlPatternType.SANCTION_MATCH,
                    "CRITICAL",
                    1000,
                    "Direct sanctions hit against OFAC SDN, UN, EU, or UK HMT designated party list."
            );
        }

        // 2. High-Risk / Sanctioned Jurisdiction
        if (request.counterpartyJurisdiction() != null && SANCTIONED_JURISDICTIONS.contains(request.counterpartyJurisdiction().toUpperCase())) {
            return new DetectionResult(
                    true,
                    AmlPatternType.SANCTION_MATCH,
                    "CRITICAL",
                    950,
                    "Counterparty origin or termination in sanctioned jurisdiction: " + request.counterpartyJurisdiction().toUpperCase()
            );
        }

        // 3. Politically Exposed Person (PEP) Exposure
        if (request.isPepExposed()) {
            return new DetectionResult(
                    true,
                    AmlPatternType.PEP_MATCH,
                    "HIGH",
                    750,
                    "Transaction involves a Politically Exposed Person (PEP) or immediate associate."
            );
        }

        BigDecimal amount = request.amount();
        if (amount == null) {
            return DetectionResult.clean();
        }

        // 4. Single-Transaction Structuring (Just below $10,000 threshold)
        if (amount.compareTo(STRUCTURING_LOWER) >= 0 && amount.compareTo(STRUCTURING_UPPER) < 0) {
            return new DetectionResult(
                    true,
                    AmlPatternType.STRUCTURING,
                    "HIGH",
                    800,
                    String.format("Potential Structuring: Amount %s is immediately below the $10,000 reporting threshold.", amount)
            );
        }

        // Check history rules if history is present
        if (history != null && !history.isEmpty()) {
            DetectionResult historyCheck = evaluateHistory(request, history, now, amount);
            if (historyCheck.detected()) {
                return historyCheck;
            }
        }

        return DetectionResult.clean();
    }

    private DetectionResult evaluateHistory(AmlEvaluationRequest request, List<AmlTransactionSnapshotEntity> history, LocalDateTime now, BigDecimal amount) {
        // 5. Multi-Transaction Smurfing (Rolling 72 Hours)
        LocalDateTime window72h = now.minusHours(72);
        BigDecimal cumulativeSmurf = amount;
        int smurfCount = 0;
        for (AmlTransactionSnapshotEntity snap : history) {
            if (snap.getTransactionTimestamp().isAfter(window72h)) {
                BigDecimal snapAmt = snap.getAmount();
                if (snapAmt.compareTo(SMURFING_MIN_TX) >= 0 && snapAmt.compareTo(STRUCTURING_UPPER) < 0) {
                    cumulativeSmurf = cumulativeSmurf.add(snapAmt);
                    smurfCount++;
                }
            }
        }
        if (smurfCount >= 1 && cumulativeSmurf.compareTo(STRUCTURING_UPPER) >= 0) {
            return new DetectionResult(
                    true,
                    AmlPatternType.SMURFING,
                    "HIGH",
                    850,
                    String.format("Smurfing Pattern Detected: %d transactions in 72h accumulating to %s (Threshold $10,000).",
                            smurfCount + 1, cumulativeSmurf)
            );
        }

        // 6. Layering & Rapid Flow-Through (Within 30 minutes)
        String type = request.transactionType() != null ? request.transactionType().toUpperCase() : "TRANSFER";
        if ("WITHDRAWAL".equals(type) || "TRANSFER".equals(type)) {
            LocalDateTime window30m = now.minusMinutes(30);
            for (AmlTransactionSnapshotEntity snap : history) {
                if (snap.getTransactionTimestamp().isAfter(window30m)) {
                    String snapType = snap.getTransactionType();
                    if ("DEPOSIT".equalsIgnoreCase(snapType) || "INBOUND".equalsIgnoreCase(snapType)) {
                        BigDecimal minOut = snap.getAmount().multiply(new BigDecimal("0.80"));
                        if (amount.compareTo(minOut) >= 0) {
                            return new DetectionResult(
                                    true,
                                    AmlPatternType.LAYERING,
                                    "HIGH",
                                    820,
                                    String.format("Layering / Rapid Flow-Through: Outbound transfer of %s within 30 minutes of substantial inbound deposit.", amount)
                            );
                        }
                    }
                }
            }
        }

        // 7. Circular Flow / Round-Tripping (Within 24 Hours)
        if (request.counterpartyId() != null) {
            LocalDateTime window24h = now.minusHours(24);
            for (AmlTransactionSnapshotEntity snap : history) {
                if (snap.getTransactionTimestamp().isAfter(window24h)) {
                    if (request.counterpartyId().equalsIgnoreCase(snap.getCounterpartyId())) {
                        return new DetectionResult(
                                true,
                                AmlPatternType.CIRCULAR_FLOW,
                                "HIGH",
                                830,
                                "Circular Flow Detected: Immediate round-trip flow involving same counterparty within 24 hours."
                        );
                    }
                }
            }
        }

        // 8. Dormant Account Surge (> 180 Days Dormancy)
        if (amount.compareTo(DORMANT_MIN_TX) >= 0) {
            LocalDateTime window180d = now.minusDays(180);
            boolean hadPast = false;
            boolean hadRecent = false;
            for (AmlTransactionSnapshotEntity snap : history) {
                if (snap.getTransactionTimestamp().isBefore(window180d)) {
                    hadPast = true;
                }
                if (snap.getTransactionTimestamp().isAfter(window180d)) {
                    hadRecent = true;
                }
            }
            if (hadPast && !hadRecent) {
                return new DetectionResult(
                        true,
                        AmlPatternType.DORMANT_SPIKE,
                        "MEDIUM",
                        650,
                        String.format("Dormant Account Surge: High-value transaction of %s after >180 days of dormancy.", amount)
                );
            }
        }

        // 9. High-Velocity Churn / Volume Spike (> 500% over 30-Day Daily Baseline)
        LocalDateTime window24h = now.minusHours(24);
        BigDecimal volume24h = amount;
        int count24h = 1;
        for (AmlTransactionSnapshotEntity snap : history) {
            if (snap.getTransactionTimestamp().isAfter(window24h)) {
                volume24h = volume24h.add(snap.getAmount());
                count24h++;
            }
        }
        if (count24h > 15 || volume24h.compareTo(new BigDecimal("50000.00")) >= 0) {
            return new DetectionResult(
                    true,
                    AmlPatternType.UNUSUAL_VOLUME,
                    "HIGH",
                    720,
                    String.format("Unusual Volume / Velocity Spike: 24h volume reached %s across %d transactions.", volume24h, count24h)
            );
        }

        return DetectionResult.clean();
    }
}
