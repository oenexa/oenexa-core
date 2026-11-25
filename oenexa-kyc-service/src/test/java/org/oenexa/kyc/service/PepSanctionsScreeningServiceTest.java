package org.oenexa.kyc.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.PepCategory;
import org.oenexa.common.constant.SanctionsMatchType;
import org.oenexa.kyc.config.TestKafkaConfig;
import org.oenexa.kyc.entity.PepScreeningEntity;
import org.oenexa.kyc.entity.SanctionsScreeningEntity;
import org.oenexa.kyc.repository.PepScreeningRepository;
import org.oenexa.kyc.repository.SanctionsScreeningRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
@Import(TestKafkaConfig.class)
@DisplayName("PepSanctionsScreeningService Integration Test Suite")
class PepSanctionsScreeningServiceTest {

    @Autowired
    private PepSanctionsScreeningService screeningService;

    @Autowired
    private SanctionsScreeningRepository sanctionsRepository;

    @Autowired
    private PepScreeningRepository pepRepository;

    @BeforeEach
    void setUp() {
        sanctionsRepository.deleteAll();
        pepRepository.deleteAll();
    }

    @Test
    @DisplayName("Given null or empty applicant name, When screening sanctions, Then return empty results")
    void testScreenSanctions_EmptyOrNull() {
        UUID customerId = UUID.randomUUID();
        assertThat(screeningService.screenSanctions(customerId, null, "US", BigDecimal.ZERO)).isEmpty();
        assertThat(screeningService.screenSanctions(customerId, "   ", "US", BigDecimal.ZERO)).isEmpty();
    }

    @Test
    @DisplayName("Given 50% ownership threshold, When screening sanctions, Then flag ownership hit")
    void testScreenSanctions_OwnershipHit() {
        UUID customerId = UUID.randomUUID();
        List<SanctionsScreeningEntity> hits = screeningService.screenSanctions(
                customerId, "ACME Holdings Ltd", "US", new BigDecimal("51.0")
        );
        assertThat(hits).isNotEmpty();
        assertThat(hits.stream().anyMatch(h -> h.getMatchType() == SanctionsMatchType.OWNERSHIP_MATCH)).isTrue();
        assertThat(screeningService.screenSanctions(customerId, "ACME Holdings Ltd", "US", null)).isEmpty();
    }

    @Test
    @DisplayName("Given sanctioned names, When matching against watchlists, Then detect exact, alias, fuzzy and phonetic hits")
    void testScreenSanctions_MatchingAlgorithms() {
        UUID customerId = UUID.randomUUID();

        // Exact match
        List<SanctionsScreeningEntity> exact = screeningService.screenSanctions(
                customerId, "Vladimir Putin", "RU", BigDecimal.ZERO
        );
        assertThat(exact).isNotEmpty();
        assertThat(exact.get(0).getMatchType()).isEqualTo(SanctionsMatchType.EXACT_MATCH);

        // Alias match
        List<SanctionsScreeningEntity> alias = screeningService.screenSanctions(
                customerId, "KIM JONG-UN", "KP", BigDecimal.ZERO
        );
        assertThat(alias).isNotEmpty();
        assertThat(alias.stream().anyMatch(h -> h.getMatchType() == SanctionsMatchType.ALIAS_MATCH)).isTrue();

        // Fuzzy match
        List<SanctionsScreeningEntity> fuzzy = screeningService.screenSanctions(
                customerId, "Bashar Al Assadd", "SY", BigDecimal.ZERO
        );
        assertThat(fuzzy).isNotEmpty();
        assertThat(fuzzy.stream().anyMatch(h -> h.getMatchType() == SanctionsMatchType.FUZZY_MATCH)).isTrue();

        // Phonetic match (soundex match with similarity < 0.85)
        List<SanctionsScreeningEntity> phonetic = screeningService.screenSanctions(
                customerId, "Kym Jyng Yn", "KP", BigDecimal.ZERO
        );
        assertThat(phonetic).isNotEmpty();
        assertThat(phonetic.stream().anyMatch(h -> h.getMatchType() == SanctionsMatchType.PHONETIC_MATCH)).isTrue();

        // Clean name
        List<SanctionsScreeningEntity> clean = screeningService.screenSanctions(
                customerId, "Alice In Wonderland", "US", new BigDecimal("10.0")
        );
        assertThat(clean).isEmpty();
    }

    @Test
    @DisplayName("Given PEP watchlist names, When screenPep is executed, Then categorize correctly")
    void testScreenPep_CategoriesAndClean() {
        UUID customerId = UUID.randomUUID();

        // Empty / null
        assertThat(screeningService.screenPep(customerId, null, "FR")).isEmpty();
        assertThat(screeningService.screenPep(customerId, "   ", "FR")).isEmpty();

        // Heads of state
        List<PepScreeningEntity> hos = screeningService.screenPep(customerId, "Emmanuel Macron", "FR");
        assertThat(hos).isNotEmpty();
        assertThat(hos.get(0).getPepCategory()).isEqualTo(PepCategory.HEADS_OF_STATE);

        // Senior politicians
        List<PepScreeningEntity> sp = screeningService.screenPep(customerId, "Rishi Sunak", "UK");
        assertThat(sp).isNotEmpty();
        assertThat(sp.get(0).getPepCategory()).isEqualTo(PepCategory.SENIOR_POLITICIANS);

        // Judicial
        List<PepScreeningEntity> judicial = screeningService.screenPep(customerId, "John Roberts", "US");
        assertThat(judicial).isNotEmpty();
        assertThat(judicial.get(0).getPepCategory()).isEqualTo(PepCategory.JUDICIAL_OFFICIALS);

        // Military
        List<PepScreeningEntity> military = screeningService.screenPep(customerId, "Charles Q Brown", "US");
        assertThat(military).isNotEmpty();
        assertThat(military.get(0).getPepCategory()).isEqualTo(PepCategory.MILITARY_OFFICIALS);

        // State enterprise
        List<PepScreeningEntity> stateEnt = screeningService.screenPep(customerId, "Amin Nasser", "SA");
        assertThat(stateEnt).isNotEmpty();
        assertThat(stateEnt.get(0).getPepCategory()).isEqualTo(PepCategory.STATE_ENTERPRISE_EXECUTIVES);

        // Political party
        List<PepScreeningEntity> party = screeningService.screenPep(customerId, "Keir Starmer", "UK");
        assertThat(party).isNotEmpty();
        assertThat(party.get(0).getPepCategory()).isEqualTo(PepCategory.POLITICAL_PARTY_OFFICIALS);

        // Family and associates
        List<PepScreeningEntity> family = screeningService.screenPep(customerId, "Brigitte Macron", "FR");
        assertThat(family).isNotEmpty();
        assertThat(family.get(0).getPepCategory()).isEqualTo(PepCategory.FAMILY_AND_CLOSE_ASSOCIATES);

        // Clean
        List<PepScreeningEntity> clean = screeningService.screenPep(customerId, "Bob The Builder", "US");
        assertThat(clean).isEmpty();
    }

    @Test
    @DisplayName("Given string helper inputs, When normalization, similarity and soundex are computed, Then verify edge cases")
    void testHelperMethods() {
        assertThat(PepSanctionsScreeningService.normalize(null)).isEmpty();
        assertThat(PepSanctionsScreeningService.normalize("  John-Paul Doe #1  ")).isEqualTo("JOHNPAUL DOE 1");

        assertThat(PepSanctionsScreeningService.calculateLevenshteinSimilarity("SAME", "SAME")).isEqualTo(1.0);
        assertThat(PepSanctionsScreeningService.calculateLevenshteinSimilarity("", "")).isEqualTo(1.0);

        assertThat(PepSanctionsScreeningService.soundex(null)).isEqualTo("0000");
        assertThat(PepSanctionsScreeningService.soundex("")).isEqualTo("0000");
        assertThat(PepSanctionsScreeningService.soundex("12345")).isEqualTo("0000");
        assertThat(PepSanctionsScreeningService.soundex("Robert")).isEqualTo("R163");
        assertThat(PepSanctionsScreeningService.soundex("Rupert")).isEqualTo("R163");
        // Test diverse consonant categories: B(1), C(2), D(3), L(4), M(5), R(6)
        assertThat(PepSanctionsScreeningService.soundex("Ashcraft")).startsWith("A");
        assertThat(PepSanctionsScreeningService.soundex("Jackson")).startsWith("J");
        assertThat(PepSanctionsScreeningService.soundex("Tymczak")).startsWith("T");
    }
}
