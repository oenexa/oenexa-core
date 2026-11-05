package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.compliance.dto.CorporateShareholderDto;
import org.oenexa.compliance.dto.UboResolutionDto;
import org.oenexa.compliance.entity.CorporateOfficerEntity;
import org.oenexa.compliance.entity.CorporateShareholderEntity;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class UboTraversalEngineTest {

    private UboTraversalEngine engine;

    @BeforeEach
    void setUp() {
        engine = new UboTraversalEngine();
    }

    @Test
    @DisplayName("Given direct individual shareholders >= 25%, When resolved, Then UBOs are identified")
    void testDirectIndividualUbos() {
        CorporateShareholderEntity sh1 = new CorporateShareholderEntity();
        sh1.setShareholderId("SH-1");
        sh1.setBusinessId("ROOT");
        sh1.setOwnerEntityId("IND-1");
        sh1.setOwnerName("Alice");
        sh1.setOwnerType("INDIVIDUAL");
        sh1.setDirectPercentage(new BigDecimal("51.00"));
        sh1.setJurisdiction("USA");

        CorporateShareholderEntity sh2 = new CorporateShareholderEntity();
        sh2.setShareholderId("SH-2");
        sh2.setBusinessId("ROOT");
        sh2.setOwnerEntityId("IND-2");
        sh2.setOwnerName("Bob");
        sh2.setOwnerType("INDIVIDUAL");
        sh2.setDirectPercentage(new BigDecimal("49.00"));
        sh2.setJurisdiction("GBR");

        Map<String, List<CorporateShareholderEntity>> graph = Map.of("ROOT", List.of(sh1, sh2));

        UboTraversalEngine.TraversalResult result = engine.resolveUbos("ROOT", graph, List.of());

        assertThat(result.ubos()).hasSize(2);
        assertThat(result.circularOwnershipDetected()).isFalse();
        assertThat(result.maxTierDepth()).isEqualTo(1);
        assertThat(result.directShareholders()).hasSize(2);
    }

    @Test
    @DisplayName("Given multi-tier indirect holding structure, When resolved, Then cumulative percentage is computed")
    void testMultiTierIndirectUbo() {
        // ROOT is 60% owned by HOLDING-1
        CorporateShareholderEntity shRoot = new CorporateShareholderEntity();
        shRoot.setShareholderId("SH-ROOT");
        shRoot.setBusinessId("ROOT");
        shRoot.setOwnerEntityId("HOLDING-1");
        shRoot.setOwnerName("Holding Corp 1");
        shRoot.setOwnerType("CORPORATE");
        shRoot.setDirectPercentage(new BigDecimal("60.00"));

        // HOLDING-1 is 50% owned by HOLDING-2
        CorporateShareholderEntity shHold1 = new CorporateShareholderEntity();
        shHold1.setShareholderId("SH-H1");
        shHold1.setBusinessId("HOLDING-1");
        shHold1.setOwnerEntityId("HOLDING-2");
        shHold1.setOwnerName("Holding Corp 2");
        shHold1.setOwnerType("CORPORATE");
        shHold1.setDirectPercentage(new BigDecimal("50.00"));

        // HOLDING-2 is 100% owned by Charlie (Individual) -> 60% * 50% * 100% = 30.00% >= 25%
        CorporateShareholderEntity shHold2 = new CorporateShareholderEntity();
        shHold2.setShareholderId("SH-H2");
        shHold2.setBusinessId("HOLDING-2");
        shHold2.setOwnerEntityId("IND-CHARLIE");
        shHold2.setOwnerName("Charlie");
        shHold2.setOwnerType("INDIVIDUAL");
        shHold2.setDirectPercentage(new BigDecimal("100.00"));
        shHold2.setJurisdiction("FRA");

        Map<String, List<CorporateShareholderEntity>> graph = Map.of(
                "ROOT", List.of(shRoot),
                "HOLDING-1", List.of(shHold1),
                "HOLDING-2", List.of(shHold2)
        );

        UboTraversalEngine.TraversalResult result = engine.resolveUbos("ROOT", graph, List.of());

        assertThat(result.ubos()).hasSize(1);
        UboResolutionDto ubo = result.ubos().get(0);
        assertThat(ubo.name()).isEqualTo("Charlie");
        assertThat(ubo.totalEffectivePercentage()).isEqualTo(new BigDecimal("30.0000"));
        assertThat(ubo.isDirectOwner()).isFalse();
        assertThat(ubo.ownershipTierDepth()).isEqualTo(3);
        assertThat(result.maxTierDepth()).isEqualTo(3);
    }

    @Test
    @DisplayName("Given multi-path ownership convergence, When resolved, Then shares from all paths are summed")
    void testMultiPathOwnershipConvergence() {
        // Path A: ROOT -> 30% to HOLD-A -> 50% to David = 15%
        CorporateShareholderEntity shA = new CorporateShareholderEntity();
        shA.setShareholderId("SH-A");
        shA.setBusinessId("ROOT");
        shA.setOwnerEntityId("HOLD-A");
        shA.setOwnerName("Hold A");
        shA.setOwnerType("CORPORATE");
        shA.setDirectPercentage(new BigDecimal("30.00"));

        CorporateShareholderEntity shDA = new CorporateShareholderEntity();
        shDA.setShareholderId("SH-DA");
        shDA.setBusinessId("HOLD-A");
        shDA.setOwnerEntityId("IND-DAVID");
        shDA.setOwnerName("David");
        shDA.setOwnerType("INDIVIDUAL");
        shDA.setDirectPercentage(new BigDecimal("50.00"));

        // Path B: ROOT -> 20% to HOLD-B -> 75% to David = 15%
        CorporateShareholderEntity shB = new CorporateShareholderEntity();
        shB.setShareholderId("SH-B");
        shB.setBusinessId("ROOT");
        shB.setOwnerEntityId("HOLD-B");
        shB.setOwnerName("Hold B");
        shB.setOwnerType("CORPORATE");
        shB.setDirectPercentage(new BigDecimal("20.00"));

        CorporateShareholderEntity shDB = new CorporateShareholderEntity();
        shDB.setShareholderId("SH-DB");
        shDB.setBusinessId("HOLD-B");
        shDB.setOwnerEntityId("IND-DAVID");
        shDB.setOwnerName("David");
        shDB.setOwnerType("INDIVIDUAL");
        shDB.setDirectPercentage(new BigDecimal("75.00"));

        Map<String, List<CorporateShareholderEntity>> graph = Map.of(
                "ROOT", List.of(shA, shB),
                "HOLD-A", List.of(shDA),
                "HOLD-B", List.of(shDB)
        );

        UboTraversalEngine.TraversalResult result = engine.resolveUbos("ROOT", graph, List.of());

        assertThat(result.ubos()).hasSize(1);
        UboResolutionDto david = result.ubos().get(0);
        // Total effective share = 15% + 15% = 30%
        assertThat(david.totalEffectivePercentage()).isEqualTo(new BigDecimal("30.0000"));
        assertThat(david.ownershipPaths()).hasSize(2);
    }

    @Test
    @DisplayName("Given circular cross-holdings, When resolved, Then cycle is detected and infinite loop prevented")
    void testCircularCrossHoldingsCycleDetection() {
        // ROOT -> 100% to HOLD-1
        CorporateShareholderEntity shRoot = new CorporateShareholderEntity();
        shRoot.setShareholderId("SH-R");
        shRoot.setBusinessId("ROOT");
        shRoot.setOwnerEntityId("HOLD-1");
        shRoot.setOwnerName("Hold 1");
        shRoot.setOwnerType("CORPORATE");
        shRoot.setDirectPercentage(new BigDecimal("100.00"));

        // HOLD-1 -> 100% to HOLD-2
        CorporateShareholderEntity shH1 = new CorporateShareholderEntity();
        shH1.setShareholderId("SH-H1");
        shH1.setBusinessId("HOLD-1");
        shH1.setOwnerEntityId("HOLD-2");
        shH1.setOwnerName("Hold 2");
        shH1.setOwnerType("CORPORATE");
        shH1.setDirectPercentage(new BigDecimal("100.00"));

        // HOLD-2 -> 100% back to HOLD-1 (circular)
        CorporateShareholderEntity shH2 = new CorporateShareholderEntity();
        shH2.setShareholderId("SH-H2");
        shH2.setBusinessId("HOLD-2");
        shH2.setOwnerEntityId("HOLD-1");
        shH2.setOwnerName("Hold 1");
        shH2.setOwnerType("CORPORATE");
        shH2.setDirectPercentage(new BigDecimal("100.00"));

        Map<String, List<CorporateShareholderEntity>> graph = Map.of(
                "ROOT", List.of(shRoot),
                "HOLD-1", List.of(shH1),
                "HOLD-2", List.of(shH2)
        );

        UboTraversalEngine.TraversalResult result = engine.resolveUbos("ROOT", graph, List.of());

        assertThat(result.circularOwnershipDetected()).isTrue();
    }

    @Test
    @DisplayName("Given dispersed ownership with no individual >= 25%, When resolved, Then Senior Managing Official is designated")
    void testSeniorManagingOfficialFallback() {
        // ROOT has 5 shareholders with 20% each (none >= 25%)
        List<CorporateShareholderEntity> shareholders = new ArrayList<>();
        for (int i = 1; i <= 5; i++) {
            CorporateShareholderEntity sh = new CorporateShareholderEntity();
            sh.setShareholderId("SH-" + i);
            sh.setBusinessId("ROOT");
            sh.setOwnerEntityId("IND-" + i);
            sh.setOwnerName("Person " + i);
            sh.setOwnerType("INDIVIDUAL");
            sh.setDirectPercentage(new BigDecimal("20.00"));
            shareholders.add(sh);
        }

        CorporateOfficerEntity md = new CorporateOfficerEntity();
        md.setOfficerId("OFF-MD");
        md.setName("Sarah CEO");
        md.setRole("MANAGING_DIRECTOR");
        md.setNationality("USA");

        CorporateOfficerEntity dir = new CorporateOfficerEntity();
        dir.setOfficerId("OFF-DIR");
        dir.setName("Tom Director");
        dir.setRole("DIRECTOR");
        dir.setNationality("USA");

        Map<String, List<CorporateShareholderEntity>> graph = Map.of("ROOT", shareholders);

        UboTraversalEngine.TraversalResult result = engine.resolveUbos("ROOT", graph, List.of(dir, md));

        assertThat(result.ubos()).hasSize(1);
        UboResolutionDto ubo = result.ubos().get(0);
        assertThat(ubo.name()).isEqualTo("Sarah CEO");
        assertThat(ubo.controlMechanism()).isEqualTo("SENIOR_MANAGING_OFFICIAL");
    }

    @Test
    @DisplayName("Given dispersed ownership with only general Director, When resolved, Then Director is designated")
    void testDirectorFallback() {
        List<CorporateShareholderEntity> shareholders = new ArrayList<>();
        CorporateShareholderEntity sh = new CorporateShareholderEntity();
        sh.setShareholderId("SH-1");
        sh.setBusinessId("ROOT");
        sh.setOwnerEntityId("IND-1");
        sh.setOwnerName("Person 1");
        sh.setOwnerType("INDIVIDUAL");
        sh.setDirectPercentage(new BigDecimal("10.00"));
        shareholders.add(sh);

        CorporateOfficerEntity dir = new CorporateOfficerEntity();
        dir.setOfficerId("OFF-DIR");
        dir.setName("Tom Director");
        dir.setRole("DIRECTOR");
        dir.setNationality("CAN");

        Map<String, List<CorporateShareholderEntity>> graph = Map.of("ROOT", shareholders);

        UboTraversalEngine.TraversalResult result = engine.resolveUbos("ROOT", graph, List.of(dir));

        assertThat(result.ubos()).hasSize(1);
        assertThat(result.ubos().get(0).name()).isEqualTo("Tom Director");
    }

    @Test
    @DisplayName("Given dispersed ownership with other roles only, When resolved, Then first officer is designated")
    void testOtherRoleFallback() {
        List<CorporateShareholderEntity> shareholders = List.of();
        CorporateOfficerEntity sec = new CorporateOfficerEntity();
        sec.setOfficerId("OFF-SEC");
        sec.setName("Paul Secretary");
        sec.setRole("SECRETARY");
        sec.setNationality("GBR");

        Map<String, List<CorporateShareholderEntity>> graph = Map.of("ROOT", shareholders);

        UboTraversalEngine.TraversalResult result = engine.resolveUbos("ROOT", graph, List.of(sec));

        assertThat(result.ubos()).hasSize(1);
        assertThat(result.ubos().get(0).name()).isEqualTo("Paul Secretary");
    }

    @Test
    @DisplayName("Given dispersed ownership with CEO and Chief Executive Officer, When resolved, Then correct officer is designated")
    void testCeoAndChiefExecutiveOfficerFallback() {
        CorporateOfficerEntity ceo = new CorporateOfficerEntity();
        ceo.setOfficerId("OFF-CEO");
        ceo.setName("Alice CEO");
        ceo.setRole("CEO");
        ceo.setNationality("USA");

        UboTraversalEngine.TraversalResult resultCeo = engine.resolveUbos("ROOT", Map.of(), List.of(ceo));
        assertThat(resultCeo.ubos()).hasSize(1);
        assertThat(resultCeo.ubos().get(0).name()).isEqualTo("Alice CEO");

        CorporateOfficerEntity chex = new CorporateOfficerEntity();
        chex.setOfficerId("OFF-CHEX");
        chex.setName("Bob Chief");
        chex.setRole("CHIEF_EXECUTIVE_OFFICER");
        chex.setNationality("USA");

        UboTraversalEngine.TraversalResult resultChex = engine.resolveUbos("ROOT", Map.of(), List.of(chex));
        assertThat(resultChex.ubos()).hasSize(1);
        assertThat(resultChex.ubos().get(0).name()).isEqualTo("Bob Chief");
    }

    @Test
    @DisplayName("Given shareholder with null direct percentage, When resolved, Then handled as zero percentage")
    void testNullDirectPercentageShareholder() {
        CorporateShareholderEntity sh = new CorporateShareholderEntity();
        sh.setShareholderId("SH-NULL");
        sh.setBusinessId("ROOT");
        sh.setOwnerEntityId("IND-NULL");
        sh.setOwnerName("Null Shareholder");
        sh.setOwnerType("INDIVIDUAL");
        sh.setDirectPercentage(null);

        Map<String, List<CorporateShareholderEntity>> graph = Map.of("ROOT", List.of(sh));
        UboTraversalEngine.TraversalResult result = engine.resolveUbos("ROOT", graph, List.of());

        assertThat(result.ubos()).isEmpty();
        assertThat(result.directShareholders()).hasSize(1);
    }

    @Test
    @DisplayName("Given empty graph and no officers, When resolved, Then empty UBO list is returned")
    void testEmptyGraphAndNoOfficers() {
        UboTraversalEngine.TraversalResult result = engine.resolveUbos("ROOT", Map.of(), null);
        assertThat(result.ubos()).isEmpty();
        assertThat(result.directShareholders()).isEmpty();

        UboTraversalEngine.TraversalResult resultEmptyList = engine.resolveUbos("ROOT", Map.of(), List.of());
        assertThat(resultEmptyList.ubos()).isEmpty();
    }
}
