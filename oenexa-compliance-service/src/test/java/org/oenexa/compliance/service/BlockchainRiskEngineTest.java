package org.oenexa.compliance.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.compliance.dto.BlockchainClusterType;
import org.oenexa.compliance.dto.BlockchainNetwork;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.ComplianceAction;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class BlockchainRiskEngineTest {

    private BlockchainRiskEngine engine;

    @BeforeEach
    void setUp() {
        engine = new BlockchainRiskEngine();
    }

    @Test
    @DisplayName("Given clean retail wallet, When evaluated, Then LOW risk and ALLOW action returned")
    void testCleanRetailWallet() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "0x1111222233334444555566667777888899990000",
                "ETH",
                false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res = engine.evaluate(req);

        assertThat(res.riskScore()).isEqualTo(5);
        assertThat(res.riskCategory()).isEqualTo(BlockchainRiskCategory.LOW);
        assertThat(res.action()).isEqualTo(ComplianceAction.ALLOW);
        assertThat(res.blocked()).isFalse();
        assertThat(res.clusterType()).isEqualTo(BlockchainClusterType.CLEAN_RETAIL);
        assertThat(res.directExposurePct()).isEqualTo(0.0);
        assertThat(res.indirectExposurePct()).isEqualTo(0.0);
        assertThat(res.hopsCount()).isEqualTo(1);
        assertThat(res.exposureBreakdown()).contains("CLEAN_RETAIL");
    }

    @Test
    @DisplayName("Given OFAC sanctioned wallet or explicit sanction flag, When evaluated, Then score is 100, CRITICAL, and blocked")
    void testSanctionedWallet() {
        // Known Tornado Cash router
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c",
                "ETH",
                false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res = engine.evaluate(req);

        assertThat(res.riskScore()).isEqualTo(100);
        assertThat(res.riskCategory()).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(res.action()).isEqualTo(ComplianceAction.BLOCK_WITHDRAWAL);
        assertThat(res.blocked()).isTrue();
        assertThat(res.hasSanctionExposure()).isTrue();
        assertThat(res.clusterType()).isEqualTo(BlockchainClusterType.OFAC_SANCTIONED);

        // Explicit flag on random address
        BlockchainScreeningRequest reqFlag = new BlockchainScreeningRequest(
                "0xabc", "ETH", "USDT", new BigDecimal("10.0"), new BigDecimal("10.0"), false, false, true, false, "cust-1"
        );
        BlockchainRiskEngine.RiskEvaluationResult resFlag = engine.evaluate(reqFlag);
        assertThat(resFlag.riskScore()).isEqualTo(100);
        assertThat(resFlag.hasSanctionExposure()).isTrue();
    }

    @Test
    @DisplayName("Given ransomware extortion address, When evaluated, Then score is 98 and FREEZE_DEPOSIT action")
    void testRansomwareAddress() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "bc1qconti2021ransomwareextortionbtc9988", "BTC", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res = engine.evaluate(req);

        assertThat(res.riskScore()).isEqualTo(98);
        assertThat(res.riskCategory()).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(res.action()).isEqualTo(ComplianceAction.FREEZE_DEPOSIT);
        assertThat(res.blocked()).isTrue();
        assertThat(res.hasRansomwareExposure()).isTrue();
        assertThat(res.clusterType()).isEqualTo(BlockchainClusterType.RANSOMWARE);

        // Explicit flag
        BlockchainScreeningRequest reqFlag = new BlockchainScreeningRequest(
                "0xrandom", "ETH", "ETH", new BigDecimal("1.0"), new BigDecimal("2000.0"), false, false, false, true, "cust-1"
        );
        BlockchainRiskEngine.RiskEvaluationResult resFlag = engine.evaluate(reqFlag);
        assertThat(resFlag.riskScore()).isEqualTo(98);
        assertThat(resFlag.hasRansomwareExposure()).isTrue();
    }

    @Test
    @DisplayName("Given mixer address, When evaluated, Then score is 95 and FREEZE_DEPOSIT action")
    void testMixerAddress() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "0x47ce0c6ed5b0ce3d3a51fdb1c52dc66a7c3c2936", "ETH", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res = engine.evaluate(req);

        assertThat(res.riskScore()).isEqualTo(95);
        assertThat(res.riskCategory()).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(res.action()).isEqualTo(ComplianceAction.FREEZE_DEPOSIT);
        assertThat(res.hasMixerExposure()).isTrue();
        assertThat(res.clusterType()).isEqualTo(BlockchainClusterType.DECENTRALIZED_MIXER);

        // Explicit flag
        BlockchainScreeningRequest reqFlag = new BlockchainScreeningRequest(
                "0xmix", "ETH", true, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult resFlag = engine.evaluate(reqFlag);
        assertThat(resFlag.riskScore()).isEqualTo(95);
        assertThat(resFlag.hasMixerExposure()).isTrue();
    }

    @Test
    @DisplayName("Given darknet marketplace address, When evaluated, Then score is 90 and BLOCK_WITHDRAWAL action")
    void testDarknetAddress() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "1hydramarketdarknetbtcaddress9999888877", "BTC", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res = engine.evaluate(req);

        assertThat(res.riskScore()).isEqualTo(90);
        assertThat(res.riskCategory()).isEqualTo(BlockchainRiskCategory.CRITICAL);
        assertThat(res.action()).isEqualTo(ComplianceAction.BLOCK_WITHDRAWAL);
        assertThat(res.hasDarknetExposure()).isTrue();
        assertThat(res.clusterType()).isEqualTo(BlockchainClusterType.DARKNET_MARKET);

        // Explicit flag
        BlockchainScreeningRequest reqFlag = new BlockchainScreeningRequest(
                "0xdark", "ETH", false, true, false
        );
        BlockchainRiskEngine.RiskEvaluationResult resFlag = engine.evaluate(reqFlag);
        assertThat(resFlag.riskScore()).isEqualTo(90);
        assertThat(resFlag.hasDarknetExposure()).isTrue();
    }

    @Test
    @DisplayName("Given phishing drainer address, When evaluated, Then score is 85, HIGH risk, and blocked")
    void testPhishingDrainer() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "0x0000db5c8b030ae7036dec94f97e248c01030002", "ETH", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res = engine.evaluate(req);

        assertThat(res.riskScore()).isEqualTo(85);
        assertThat(res.riskCategory()).isEqualTo(BlockchainRiskCategory.HIGH);
        assertThat(res.action()).isEqualTo(ComplianceAction.BLOCK_WITHDRAWAL);
        assertThat(res.blocked()).isTrue();
        assertThat(res.clusterType()).isEqualTo(BlockchainClusterType.SCAM_PHISHING);
    }

    @Test
    @DisplayName("Given Tier 1 licensed VASP hot wallet, When evaluated, Then score is 10 and ALLOW action")
    void testTier1LicensedVasp() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "0x50382893caede8ee5116768798a731fe9f3325fe", "ETH", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res = engine.evaluate(req);

        assertThat(res.riskScore()).isEqualTo(10);
        assertThat(res.riskCategory()).isEqualTo(BlockchainRiskCategory.LOW);
        assertThat(res.action()).isEqualTo(ComplianceAction.ALLOW);
        assertThat(res.clusterType()).isEqualTo(BlockchainClusterType.LICENSED_VASP_TIER_1);
    }

    @Test
    @DisplayName("Given DeFi bluechip liquidity pool, When evaluated, Then score is 20 and ALLOW action")
    void testDefiBluechip() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                "0x88e6a0c2ddd26feeb64f039a2c41296fcb3f5640", "ETH", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res = engine.evaluate(req);

        assertThat(res.riskScore()).isEqualTo(20);
        assertThat(res.riskCategory()).isEqualTo(BlockchainRiskCategory.LOW);
        assertThat(res.action()).isEqualTo(ComplianceAction.ALLOW);
        assertThat(res.clusterType()).isEqualTo(BlockchainClusterType.DEFI_BLUECHIP);
    }

    @Test
    @DisplayName("Given multi-hop high risk address (prefix 0xdead and bc1qbad), When evaluated, Then score is 70 and REVIEW action")
    void testMultiHopHighRisk() {
        BlockchainScreeningRequest req1 = new BlockchainScreeningRequest(
                "0xdeadbeef1234567890abcdef", "ETH", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res1 = engine.evaluate(req1);

        assertThat(res1.riskScore()).isEqualTo(70);
        assertThat(res1.riskCategory()).isEqualTo(BlockchainRiskCategory.HIGH);
        assertThat(res1.action()).isEqualTo(ComplianceAction.REVIEW);
        assertThat(res1.hopsCount()).isEqualTo(2);
        assertThat(res1.indirectExposurePct()).isEqualTo(60.0);
        assertThat(res1.clusterType()).isEqualTo(BlockchainClusterType.HIGH_RISK_EXCHANGE);

        // BTC variant bc1qbad
        BlockchainScreeningRequest req2 = new BlockchainScreeningRequest(
                "bc1qbad998877665544332211", "BTC", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res2 = engine.evaluate(req2);
        assertThat(res2.riskScore()).isEqualTo(70);
        assertThat(res2.clusterType()).isEqualTo(BlockchainClusterType.HIGH_RISK_EXCHANGE);
    }

    @Test
    @DisplayName("Given multi-hop gambling address (prefix 0x777 and bc1q777), When evaluated, Then score is 50 and REVIEW action")
    void testMultiHopGambling() {
        BlockchainScreeningRequest req1 = new BlockchainScreeningRequest(
                "0x777casino1234567890abcdef", "ETH", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res1 = engine.evaluate(req1);

        assertThat(res1.riskScore()).isEqualTo(50);
        assertThat(res1.riskCategory()).isEqualTo(BlockchainRiskCategory.MEDIUM);
        assertThat(res1.action()).isEqualTo(ComplianceAction.REVIEW);
        assertThat(res1.hopsCount()).isEqualTo(2);
        assertThat(res1.indirectExposurePct()).isEqualTo(40.0);
        assertThat(res1.clusterType()).isEqualTo(BlockchainClusterType.GAMBLING);

        // BTC variant bc1q777
        BlockchainScreeningRequest req2 = new BlockchainScreeningRequest(
                "bc1q777roll99887766554433", "BTC", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res2 = engine.evaluate(req2);
        assertThat(res2.riskScore()).isEqualTo(50);
        assertThat(res2.clusterType()).isEqualTo(BlockchainClusterType.GAMBLING);
    }

    @Test
    @DisplayName("Given null address in request, When evaluated, Then safe clean defaults returned")
    void testNullAddress() {
        BlockchainScreeningRequest req = new BlockchainScreeningRequest(
                null, "ETH", false, false, false
        );
        BlockchainRiskEngine.RiskEvaluationResult res = engine.evaluate(req);

        assertThat(res.riskScore()).isEqualTo(5);
        assertThat(res.action()).isEqualTo(ComplianceAction.ALLOW);
    }

    @Test
    @DisplayName("Given enums BlockchainClusterType, ComplianceAction, and BlockchainNetwork, When accessed, Then all getters work")
    void testEnums() {
        for (BlockchainClusterType ct : BlockchainClusterType.values()) {
            assertThat(ct.getBaselineScore()).isGreaterThanOrEqualTo(0);
            assertThat(ct.getDescription()).isNotBlank();
            ct.isSevereIllicit();
        }

        for (ComplianceAction ca : ComplianceAction.values()) {
            assertThat(ca.getDescription()).isNotBlank();
        }

        for (BlockchainNetwork bn : BlockchainNetwork.values()) {
            assertThat(bn.getDisplayName()).isNotBlank();
            assertThat(BlockchainNetwork.fromString(bn.name())).isEqualTo(bn);
            assertThat(BlockchainNetwork.fromString(bn.getDisplayName())).isEqualTo(bn);
        }

        assertThat(BlockchainNetwork.fromString(null)).isEqualTo(BlockchainNetwork.ETH);
        assertThat(BlockchainNetwork.fromString("   ")).isEqualTo(BlockchainNetwork.ETH);
        assertThat(BlockchainNetwork.fromString("UNKNOWN_XYZ")).isEqualTo(BlockchainNetwork.ETH);
    }
}
