package org.oenexa.kyc.service;

import org.oenexa.common.constant.PepCategory;
import org.oenexa.common.constant.SanctionsMatchType;
import org.oenexa.kyc.entity.PepScreeningEntity;
import org.oenexa.kyc.entity.SanctionsScreeningEntity;
import org.oenexa.kyc.repository.PepScreeningRepository;
import org.oenexa.kyc.repository.SanctionsScreeningRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.*;

@Service
public class PepSanctionsScreeningService {

    private final SanctionsScreeningRepository sanctionsRepository;
    private final PepScreeningRepository pepRepository;

    private static final List<SanctionEntry> SANCTIONED_WATCHLIST = List.of(
            new SanctionEntry("VLADIMIR PUTIN", List.of("PUTIN", "VLADIMIR VLADIMIROVICH"), "OFAC", "SDGT"),
            new SanctionEntry("KIM JONG UN", List.of("KIM JONG-UN", "KIM JONG EUN"), "UN", "DPRK-SANCTIONS"),
            new SanctionEntry("BASHAR AL ASSAD", List.of("BASHAR ASSAD", "ASSAD"), "EU", "SYRIA-REGIME"),
            new SanctionEntry("NICOLAS MADURO", List.of("MADURO MOROS", "NICOLAS MADURO MOROS"), "UK_HMT", "VENEZUELA-SANCTIONS"),
            new SanctionEntry("SERGEY SHOYGU", List.of("SHOIGU", "SERGEI SHOIGU"), "LOCAL", "SPECIAL-MEASURES")
    );

    private static final List<PepEntry> PEP_WATCHLIST = List.of(
            new PepEntry("EMMANUEL MACRON", PepCategory.HEADS_OF_STATE, "France", "President of the Republic"),
            new PepEntry("RISHI SUNAK", PepCategory.SENIOR_POLITICIANS, "United Kingdom", "Member of Parliament / Former PM"),
            new PepEntry("JOHN ROBERTS", PepCategory.JUDICIAL_OFFICIALS, "United States", "Chief Justice Supreme Court"),
            new PepEntry("CHARLES Q BROWN", PepCategory.MILITARY_OFFICIALS, "United States", "Chairman Joint Chiefs"),
            new PepEntry("AMIN NASSER", PepCategory.STATE_ENTERPRISE_EXECUTIVES, "Saudi Arabia", "CEO State Enterprise"),
            new PepEntry("KEIR STARMER", PepCategory.POLITICAL_PARTY_OFFICIALS, "United Kingdom", "Prime Minister & Party Leader"),
            new PepEntry("BRIGITTE MACRON", PepCategory.FAMILY_AND_CLOSE_ASSOCIATES, "France", "Spouse of Head of State")
    );

    public PepSanctionsScreeningService(
            SanctionsScreeningRepository sanctionsRepository,
            PepScreeningRepository pepRepository
    ) {
        this.sanctionsRepository = sanctionsRepository;
        this.pepRepository = pepRepository;
    }

    @Value("${oenexa.kyc.beneficial-ownership-threshold:50.00}")
    private BigDecimal beneficialOwnershipThreshold = new BigDecimal("50.00");

    @Transactional
    public List<SanctionsScreeningEntity> screenSanctions(
            UUID customerId,
            String fullName,
            String country,
            BigDecimal ownershipPercentage
    ) {
        List<SanctionsScreeningEntity> results = new ArrayList<>();
        if (fullName == null || fullName.trim().isEmpty()) {
            return results;
        }

        String target = normalize(fullName);
        String targetSoundex = soundex(target);

        if (ownershipPercentage != null && ownershipPercentage.compareTo(beneficialOwnershipThreshold) >= 0) {
            SanctionsScreeningEntity ownershipHit = new SanctionsScreeningEntity();
            ownershipHit.setCustomerId(customerId);
            ownershipHit.setSanctioned(true);
            ownershipHit.setListName("OFAC");
            ownershipHit.setMatchType(SanctionsMatchType.OWNERSHIP_MATCH);
            ownershipHit.setMatchedEntityName(
                    "Ownership Threshold Exceeded (" + ownershipPercentage.stripTrailingZeros().toPlainString() + "%)"
            );
            ownershipHit.setMatchScore(100.0);
            ownershipHit.setSanctionProgram("50_PERCENT_RULE");
            results.add(sanctionsRepository.save(ownershipHit));
        }

        for (SanctionEntry entry : SANCTIONED_WATCHLIST) {
            String entryName = normalize(entry.primaryName());

            // 1. Exact Match
            if (target.equals(entryName)) {
                results.add(saveSanctionsHit(customerId, entry, SanctionsMatchType.EXACT_MATCH, entry.primaryName(), 100.0));
                continue;
            }

            // 2. Alias Match
            boolean aliasFound = false;
            for (String alias : entry.aliases()) {
                if (target.equals(normalize(alias))) {
                    results.add(saveSanctionsHit(customerId, entry, SanctionsMatchType.ALIAS_MATCH, alias, 95.0));
                    aliasFound = true;
                    break;
                }
            }
            if (aliasFound) {
                continue;
            }

            // 3. Fuzzy Match
            double similarity = calculateLevenshteinSimilarity(target, entryName);
            if (similarity >= 0.85) {
                results.add(saveSanctionsHit(customerId, entry, SanctionsMatchType.FUZZY_MATCH, entry.primaryName(), similarity * 100.0));
                continue;
            }

            // 4. Phonetic Match
            String entrySoundex = soundex(entryName);
            if (targetSoundex.equals(entrySoundex)) {
                results.add(saveSanctionsHit(customerId, entry, SanctionsMatchType.PHONETIC_MATCH, entry.primaryName(), 80.0));
            }
        }

        return results;
    }

    @Transactional
    public List<PepScreeningEntity> screenPep(
            UUID customerId,
            String fullName,
            String country
    ) {
        List<PepScreeningEntity> results = new ArrayList<>();
        if (fullName == null || fullName.trim().isEmpty()) {
            return results;
        }

        String target = normalize(fullName);

        for (PepEntry entry : PEP_WATCHLIST) {
            String entryName = normalize(entry.name());
            double similarity = calculateLevenshteinSimilarity(target, entryName);

            if (similarity >= 0.85) {
                PepScreeningEntity hit = new PepScreeningEntity();
                hit.setCustomerId(customerId);
                hit.setPep(true);
                hit.setPepCategory(entry.category());
                hit.setMatchedName(entry.name());
                hit.setCountry(entry.country());
                hit.setPosition(entry.position());
                hit.setConfidenceScore(similarity * 100.0);
                results.add(pepRepository.save(hit));
            }
        }

        return results;
    }

    private SanctionsScreeningEntity saveSanctionsHit(
            UUID customerId,
            SanctionEntry entry,
            SanctionsMatchType matchType,
            String matchedName,
            double score
    ) {
        SanctionsScreeningEntity entity = new SanctionsScreeningEntity();
        entity.setCustomerId(customerId);
        entity.setSanctioned(true);
        entity.setListName(entry.listName());
        entity.setMatchType(matchType);
        entity.setMatchedEntityName(matchedName);
        entity.setMatchScore(score);
        entity.setSanctionProgram(entry.program());
        return sanctionsRepository.save(entity);
    }

    public static String normalize(String input) {
        if (input == null) {
            return "";
        }
        return input.trim().toUpperCase().replaceAll("[^A-Z0-9 ]", "").replaceAll("\\s+", " ");
    }

    public static double calculateLevenshteinSimilarity(String s1, String s2) {
        if (s1.equals(s2)) {
            return 1.0;
        }
        int maxLen = Math.max(s1.length(), s2.length());
        int distance = computeLevenshteinDistance(s1, s2);
        return 1.0 - ((double) distance / maxLen);
    }

    public static int computeLevenshteinDistance(String s1, String s2) {
        int[] prev = new int[s2.length() + 1];
        for (int j = 0; j <= s2.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= s1.length(); i++) {
            int[] curr = new int[s2.length() + 1];
            curr[0] = i;
            for (int j = 1; j <= s2.length(); j++) {
                int cost = (s1.charAt(i - 1) == s2.charAt(j - 1)) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            prev = curr;
        }
        return prev[s2.length()];
    }

    public static String soundex(String input) {
        if (input == null || input.isEmpty()) {
            return "0000";
        }
        String s = input.toUpperCase().replaceAll("[^A-Z]", "");
        if (s.isEmpty()) {
            return "0000";
        }
        StringBuilder out = new StringBuilder();
        out.append(s.charAt(0));

        char prev = getSoundexCode(s.charAt(0));
        for (int i = 1; i < s.length() && out.length() < 4; i++) {
            char code = getSoundexCode(s.charAt(i));
            if (code != '0' && code != prev) {
                out.append(code);
                prev = code;
            } else if (code == '0') {
                prev = '0';
            }
        }
        while (out.length() < 4) {
            out.append('0');
        }
        return out.toString();
    }

    private static char getSoundexCode(char c) {
        return switch (c) {
            case 'B', 'F', 'P', 'V' -> '1';
            case 'C', 'G', 'J', 'K', 'Q', 'S', 'X', 'Z' -> '2';
            case 'D', 'T' -> '3';
            case 'L' -> '4';
            case 'M', 'N' -> '5';
            case 'R' -> '6';
            default -> '0';
        };
    }

    public record SanctionEntry(String primaryName, List<String> aliases, String listName, String program) {}
    public record PepEntry(String name, PepCategory category, String country, String position) {}
}
