package org.oenexa.compliance.service;

import org.oenexa.compliance.dto.CorporateOfficerDto;
import org.oenexa.compliance.dto.CorporateShareholderDto;
import org.oenexa.compliance.dto.CorporateTreeSummaryDto;
import org.oenexa.compliance.dto.UboResolutionDto;
import org.oenexa.compliance.entity.CorporateOfficerEntity;
import org.oenexa.compliance.entity.CorporateShareholderEntity;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Component
public class UboTraversalEngine {

    public static final BigDecimal UBO_THRESHOLD_PERCENT = new BigDecimal("25.00");

    public record TraversalResult(
            List<UboResolutionDto> ubos,
            int maxTierDepth,
            boolean circularOwnershipDetected,
            List<CorporateShareholderDto> directShareholders
    ) {}

    private static class IndividualAccumulator {
        String name;
        String nationality;
        boolean isPep;
        boolean isSanctionListed;
        int minDepth = Integer.MAX_VALUE;
        boolean directOwner = false;
        BigDecimal totalShare = BigDecimal.ZERO;
        List<String> paths = new ArrayList<>();
    }

    public TraversalResult resolveUbos(
            String rootBusinessId,
            Map<String, List<CorporateShareholderEntity>> shareholderGraph,
            List<CorporateOfficerEntity> rootOfficers
    ) {
        Map<String, IndividualAccumulator> accumulators = new HashMap<>();
        Set<String> currentPath = new HashSet<>();
        boolean[] cycleDetected = new boolean[]{false};
        int[] maxDepth = new int[]{1};

        currentPath.add(rootBusinessId);
        traverse(rootBusinessId, BigDecimal.ONE, 1, shareholderGraph, accumulators, currentPath, "Root (" + rootBusinessId + ")", cycleDetected, maxDepth);

        List<UboResolutionDto> ubos = new ArrayList<>();
        for (Map.Entry<String, IndividualAccumulator> entry : accumulators.entrySet()) {
            IndividualAccumulator acc = entry.getValue();
            BigDecimal normalizedShare = acc.totalShare.setScale(4, RoundingMode.HALF_UP);
            if (normalizedShare.compareTo(UBO_THRESHOLD_PERCENT) >= 0) {
                ubos.add(new UboResolutionDto(
                        entry.getKey(),
                        acc.name,
                        acc.nationality,
                        normalizedShare,
                        acc.directOwner,
                        acc.minDepth,
                        "VOTING_EQUITY",
                        acc.isPep,
                        acc.isSanctionListed,
                        acc.paths
                ));
            }
        }

        // FATF Fallback: If no >=25% equity owner exists, designate Senior Managing Official
        if (ubos.isEmpty() && rootOfficers != null && !rootOfficers.isEmpty()) {
            CorporateOfficerEntity seniorOfficer = findSeniorOfficer(rootOfficers);
            ubos.add(new UboResolutionDto(
                    seniorOfficer.getOfficerId(),
                    seniorOfficer.getName(),
                    seniorOfficer.getNationality(),
                    BigDecimal.ZERO,
                    false,
                    1,
                    "SENIOR_MANAGING_OFFICIAL",
                    seniorOfficer.isPep(),
                    seniorOfficer.isSanctionListed(),
                    List.of("Designated Senior Managing Official (" + seniorOfficer.getRole() + ")")
            ));
        }

        // Collect direct shareholders
        List<CorporateShareholderDto> directShareholders = new ArrayList<>();
        List<CorporateShareholderEntity> directList = shareholderGraph.get(rootBusinessId);
        if (directList != null) {
            for (CorporateShareholderEntity s : directList) {
                directShareholders.add(new CorporateShareholderDto(
                        s.getShareholderId(),
                        s.getBusinessId(),
                        s.getOwnerEntityId(),
                        s.getOwnerName(),
                        s.getOwnerType(),
                        s.getDirectPercentage(),
                        s.getVotingRightsPercentage(),
                        s.getShareClass(),
                        s.isNominee(),
                        s.getJurisdiction(),
                        s.isPep(),
                        s.isSanctionListed()
                ));
            }
        }

        return new TraversalResult(ubos, maxDepth[0], cycleDetected[0], directShareholders);
    }

    private void traverse(
            String currentBusinessId,
            BigDecimal currentMultiplier,
            int currentDepth,
            Map<String, List<CorporateShareholderEntity>> graph,
            Map<String, IndividualAccumulator> accumulators,
            Set<String> path,
            String pathTrace,
            boolean[] cycleDetected,
            int[] maxDepth
    ) {
        if (currentDepth > maxDepth[0]) {
            maxDepth[0] = currentDepth;
        }

        List<CorporateShareholderEntity> shareholders = graph.get(currentBusinessId);
        if (shareholders == null || shareholders.isEmpty()) {
            return;
        }

        for (CorporateShareholderEntity s : shareholders) {
            String ownerId = s.getOwnerEntityId();
            BigDecimal directPct = s.getDirectPercentage() != null ? s.getDirectPercentage() : BigDecimal.ZERO;
            BigDecimal shareFraction = directPct.divide(new BigDecimal("100"), 6, RoundingMode.HALF_UP);
            BigDecimal effectiveMultiplier = currentMultiplier.multiply(shareFraction);

            String nextTrace = pathTrace + " -> " + s.getOwnerName() + " (" + directPct.toPlainString() + "%)";

            if ("INDIVIDUAL".equalsIgnoreCase(s.getOwnerType())) {
                BigDecimal effectivePercentage = effectiveMultiplier.multiply(new BigDecimal("100")).setScale(4, RoundingMode.HALF_UP);
                IndividualAccumulator acc = accumulators.computeIfAbsent(ownerId, k -> {
                    IndividualAccumulator newAcc = new IndividualAccumulator();
                    newAcc.name = s.getOwnerName();
                    newAcc.nationality = s.getJurisdiction();
                    newAcc.isPep = s.isPep();
                    newAcc.isSanctionListed = s.isSanctionListed();
                    return newAcc;
                });
                acc.totalShare = acc.totalShare.add(effectivePercentage);
                if (currentDepth < acc.minDepth) {
                    acc.minDepth = currentDepth;
                }
                if (currentDepth == 1) {
                    acc.directOwner = true;
                }
                acc.paths.add(nextTrace);
            } else {
                // Corporate / Holding entity traversal
                if (path.contains(ownerId)) {
                    cycleDetected[0] = true;
                } else {
                    path.add(ownerId);
                    traverse(ownerId, effectiveMultiplier, currentDepth + 1, graph, accumulators, path, nextTrace, cycleDetected, maxDepth);
                    path.remove(ownerId);
                }
            }
        }
    }

    private CorporateOfficerEntity findSeniorOfficer(List<CorporateOfficerEntity> officers) {
        for (CorporateOfficerEntity officer : officers) {
            String role = officer.getRole();
            if ("MANAGING_DIRECTOR".equalsIgnoreCase(role) || "CHIEF_EXECUTIVE_OFFICER".equalsIgnoreCase(role) || "CEO".equalsIgnoreCase(role)) {
                return officer;
            }
        }
        for (CorporateOfficerEntity officer : officers) {
            if ("DIRECTOR".equalsIgnoreCase(officer.getRole())) {
                return officer;
            }
        }
        return officers.get(0);
    }
}
