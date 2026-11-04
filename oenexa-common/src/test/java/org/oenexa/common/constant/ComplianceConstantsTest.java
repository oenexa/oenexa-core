package org.oenexa.common.constant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ComplianceEvaluationResult;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ComplianceConstantsTest {

    @Test
    @DisplayName("Given various scores, When TrustTier.fromScore is called, Then correct tier is resolved")
    void testTrustTierMapping() {
        assertThat(TrustTier.fromScore(950)).isEqualTo(TrustTier.TRUSTED);
        assertThat(TrustTier.fromScore(900)).isEqualTo(TrustTier.TRUSTED);
        assertThat(TrustTier.fromScore(850)).isEqualTo(TrustTier.LOW_RISK);
        assertThat(TrustTier.fromScore(700)).isEqualTo(TrustTier.LOW_RISK);
        assertThat(TrustTier.fromScore(600)).isEqualTo(TrustTier.MEDIUM_RISK);
        assertThat(TrustTier.fromScore(500)).isEqualTo(TrustTier.MEDIUM_RISK);
        assertThat(TrustTier.fromScore(400)).isEqualTo(TrustTier.HIGH_RISK);
        assertThat(TrustTier.fromScore(300)).isEqualTo(TrustTier.HIGH_RISK);
        assertThat(TrustTier.fromScore(200)).isEqualTo(TrustTier.RESTRICTED);
        assertThat(TrustTier.fromScore(0)).isEqualTo(TrustTier.RESTRICTED);

        assertThat(TrustTier.TRUSTED.getMinScore()).isEqualTo(900);
        assertThat(TrustTier.TRUSTED.getMaxScore()).isEqualTo(1000);
        assertThat(TrustTier.TRUSTED.getDescription()).contains("Trusted");
    }

    @Test
    @DisplayName("Given various scores, When BlockchainRiskCategory.fromScore is called, Then correct category is resolved")
    void testBlockchainRiskCategoryMapping() {
        assertThat(BlockchainRiskCategory.fromScore(95)).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(BlockchainRiskCategory.fromScore(86)).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(BlockchainRiskCategory.fromScore(75)).isEqualTo(BlockchainRiskCategory.HIGH);
        assertThat(BlockchainRiskCategory.fromScore(61)).isEqualTo(BlockchainRiskCategory.HIGH);
        assertThat(BlockchainRiskCategory.fromScore(40)).isEqualTo(BlockchainRiskCategory.MEDIUM);
        assertThat(BlockchainRiskCategory.fromScore(26)).isEqualTo(BlockchainRiskCategory.MEDIUM);
        assertThat(BlockchainRiskCategory.fromScore(10)).isEqualTo(BlockchainRiskCategory.LOW);
        assertThat(BlockchainRiskCategory.fromScore(0)).isEqualTo(BlockchainRiskCategory.LOW);

        assertThat(BlockchainRiskCategory.CRITICAL.getMinScore()).isEqualTo(86);
        assertThat(BlockchainRiskCategory.CRITICAL.getMaxScore()).isEqualTo(100);
        assertThat(BlockchainRiskCategory.CRITICAL.getDescription()).contains("Critical");
    }

    @Test
    @DisplayName("Given KycVerificationLevels, When getters are called, Then proper limits are returned")
    void testKycVerificationLevels() {
        assertThat(KycVerificationLevel.L1_BASIC.getDailyLimit()).isEqualTo(new BigDecimal("2000.00"));
        assertThat(KycVerificationLevel.L2_VERIFIED.getDailyLimit()).isEqualTo(new BigDecimal("50000.00"));
        assertThat(KycVerificationLevel.L3_ENHANCED.getDailyLimit()).isEqualTo(new BigDecimal("500000.00"));
        assertThat(KycVerificationLevel.L4_INSTITUTIONAL.getDailyLimit()).isEqualTo(new BigDecimal("10000000.00"));
        assertThat(KycVerificationLevel.L0_UNVERIFIED.getDailyLimit()).isEqualTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Given ComplianceEvaluationResult factory methods, When created, Then fields are populated correctly")
    void testComplianceEvaluationResultFactories() {
        ComplianceEvaluationResult approved = ComplianceEvaluationResult.approved(
                "eval-1", "user-1", "corr-1", 950, KycVerificationLevel.L2_VERIFIED, "sig-1"
        );
        assertThat(approved.approved()).isTrue();
        assertThat(approved.decision()).isEqualTo(ComplianceDecision.APPROVED);
        assertThat(approved.trustTier()).isEqualTo(TrustTier.TRUSTED);
        assertThat(approved.violations()).isEmpty();

        ComplianceEvaluationResult rejected = ComplianceEvaluationResult.rejected(
                "eval-2", "user-2", "corr-2", 200, KycVerificationLevel.L0_UNVERIFIED,
                List.of("SANCTION_LIST_HIT"), "sig-2"
        );
        assertThat(rejected.approved()).isFalse();
        assertThat(rejected.decision()).isEqualTo(ComplianceDecision.REJECTED);
        assertThat(rejected.trustTier()).isEqualTo(TrustTier.RESTRICTED);
        assertThat(rejected.violations()).containsExactly("SANCTION_LIST_HIT");
    }
}
