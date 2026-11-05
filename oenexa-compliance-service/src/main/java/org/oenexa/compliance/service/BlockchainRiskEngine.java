package org.oenexa.compliance.service;

import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.compliance.dto.BlockchainClusterType;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.ComplianceAction;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;

@Component
public class BlockchainRiskEngine {

    // Known Registry Clusters
    private static final Set<String> SANCTIONED_ADDRESSES = Set.of(
            "0x8576acc5c05d6ce88f4e49bf65bdf0c62f91353c", // Tornado Cash Router
            "0xd90e2f925da726b50c4ed8d0fb90ad053324f31b", // Tornado Cash 0.1 ETH
            "0xd4b488a753f200e62688497c67271001f2780182", // Ronin Exploiter
            "bc1qa5wkgaew2dkv56kfvj49j0av5nml45x9ek9hz6",  // OFAC BTC Specially Designated
            "0x1da5821544e25c636c1417ba96ade4cf6d2f9b5a", // Lazarus Group ETH
            "12cgpstjnv8jh8l48e69wqpc4qcaw89766"          // Garantex BTC
    );

    private static final Set<String> MIXER_ADDRESSES = Set.of(
            "0x722122df12d45b45284818ab205d6a859027857d", // Tornado Cash Gitcoin
            "0x47ce0c6ed5b0ce3d3a51fdb1c52dc66a7c3c2936", // Tornado Cash 1 ETH
            "bc1qcoinjoinwasabianonymitypool669988772211" // CoinJoin Wasabi
    );

    private static final Set<String> DARKNET_ADDRESSES = Set.of(
            "1hydramarketdarknetbtcaddress9999888877",    // Hydra Market
            "bc1qsilkroadrecoveredfbiaddress22334455"      // Silk Road cluster
    );

    private static final Set<String> RANSOMWARE_ADDRESSES = Set.of(
            "bc1qconti2021ransomwareextortionbtc9988",    // Conti Ransomware
            "1lockbit30ransomwarepaymentbtcaddress"       // LockBit 3.0
    );

    private static final Set<String> PHISHING_DRAINERS = Set.of(
            "0x0000db5c8b030ae7036dec94f97e248c01030002", // Inferno Drainer
            "0x742d35cc6634c0532925a3b844bc454e4438f44e"  // Pink Drainer
    );

    private static final Set<String> LICENSED_VASPS = Set.of(
            "0x50382893caede8ee5116768798a731fe9f3325fe", // Coinbase Hot Wallet
            "0x28c6c06298d514db089934071355e5743bf21d60", // Binance 14
            "0x2910543af39aba0cd09dbb2d50200b3e800a63d2"  // Kraken Hot Wallet
    );

    private static final Set<String> DEFI_BLUECHIP = Set.of(
            "0x88e6a0c2ddd26feeb64f039a2c41296fcb3f5640", // Uniswap V3 Pool
            "0x87870bca3f3fd6335c3f4ce8392d69350b4fa4e2"  // Aave V3 Pool
    );

    public record RiskEvaluationResult(
            int riskScore,
            BlockchainRiskCategory riskCategory,
            ComplianceAction action,
            BlockchainClusterType clusterType,
            double directExposurePct,
            double indirectExposurePct,
            int hopsCount,
            boolean hasMixerExposure,
            boolean hasDarknetExposure,
            boolean hasSanctionExposure,
            boolean hasRansomwareExposure,
            boolean blocked,
            String clusterLabel,
            String exposureBreakdown
    ) {}

    public RiskEvaluationResult evaluate(BlockchainScreeningRequest request) {
        String addr = request.walletAddress() != null
                ? request.walletAddress().trim().toLowerCase(Locale.ROOT)
                : "";

        boolean isSanction = request.checkSanctionExposure() || SANCTIONED_ADDRESSES.contains(addr);
        boolean isMixer = request.checkMixerExposure() || MIXER_ADDRESSES.contains(addr);
        boolean isDarknet = request.checkDarknetExposure() || DARKNET_ADDRESSES.contains(addr);
        boolean isRansomware = request.checkRansomwareExposure() || RANSOMWARE_ADDRESSES.contains(addr);
        boolean isPhishing = PHISHING_DRAINERS.contains(addr);
        boolean isLicensedVasp = LICENSED_VASPS.contains(addr);
        boolean isDefiBluechip = DEFI_BLUECHIP.contains(addr);

        BlockchainClusterType clusterType = BlockchainClusterType.CLEAN_RETAIL;
        String clusterLabel = "Clean Retail Wallet";
        int score = 5;
        double directPct = 0.0;
        double indirectPct = 0.0;
        int hops = 1;
        boolean blocked = false;
        ComplianceAction action = ComplianceAction.ALLOW;

        if (isSanction) {
            clusterType = BlockchainClusterType.OFAC_SANCTIONED;
            clusterLabel = "OFAC Specially Designated Nationals Cluster";
            score = 100;
            directPct = 100.0;
            blocked = true;
            action = ComplianceAction.BLOCK_WITHDRAWAL;
        } else if (isRansomware) {
            clusterType = BlockchainClusterType.RANSOMWARE;
            clusterLabel = "Extortion & Ransomware Cluster";
            score = 98;
            directPct = 100.0;
            blocked = true;
            action = ComplianceAction.FREEZE_DEPOSIT;
        } else if (isMixer) {
            clusterType = BlockchainClusterType.DECENTRALIZED_MIXER;
            clusterLabel = "Decentralized Anonymizing Mixer Pool";
            score = 95;
            directPct = 95.0;
            blocked = true;
            action = ComplianceAction.FREEZE_DEPOSIT;
        } else if (isDarknet) {
            clusterType = BlockchainClusterType.DARKNET_MARKET;
            clusterLabel = "Illicit Darknet Marketplace Node";
            score = 90;
            directPct = 90.0;
            blocked = true;
            action = ComplianceAction.BLOCK_WITHDRAWAL;
        } else if (isPhishing) {
            clusterType = BlockchainClusterType.SCAM_PHISHING;
            clusterLabel = "Malicious Phishing Drainer Contract";
            score = 85;
            directPct = 85.0;
            blocked = true;
            action = ComplianceAction.BLOCK_WITHDRAWAL;
        } else if (isLicensedVasp) {
            clusterType = BlockchainClusterType.LICENSED_VASP_TIER_1;
            clusterLabel = "Tier 1 Regulated Exchange Infrastructure";
            score = 10;
            action = ComplianceAction.ALLOW;
        } else if (isDefiBluechip) {
            clusterType = BlockchainClusterType.DEFI_BLUECHIP;
            clusterLabel = "Audited Top-Tier Liquidity Protocol";
            score = 20;
            action = ComplianceAction.ALLOW;
        }

        // Multi-hop Indirect Exposure Calculation Simulation (e.g. 2-hop / 3-hop proximity)
        if (score < 80) {
            // Check heuristic 2-hop indicators for semi-tainted addresses
            if (addr.startsWith("0xdead") || addr.startsWith("bc1qbad")) {
                clusterType = BlockchainClusterType.HIGH_RISK_EXCHANGE;
                clusterLabel = "High-Risk Unlicensed Exchange Cluster";
                score = 70;
                directPct = 20.0;
                indirectPct = 60.0;
                hops = 2;
                action = ComplianceAction.REVIEW;
            } else if (addr.startsWith("0x777") || addr.startsWith("bc1q777")) {
                clusterType = BlockchainClusterType.GAMBLING;
                clusterLabel = "Unregulated High-Volume Gambling";
                score = 50;
                directPct = 10.0;
                indirectPct = 40.0;
                hops = 2;
                action = ComplianceAction.REVIEW;
            }
        }

        BlockchainRiskCategory category = BlockchainRiskCategory.fromScore(score);

        String breakdown = String.format(Locale.ROOT,
                "Direct Exposure: %.1f%% | Indirect Exposure: %.1f%% | Hops: %d | Primary Cluster: %s",
                directPct, indirectPct, hops, clusterType.name());

        return new RiskEvaluationResult(
                score,
                category,
                action,
                clusterType,
                directPct,
                indirectPct,
                hops,
                isMixer,
                isDarknet,
                isSanction,
                isRansomware,
                blocked,
                clusterLabel,
                breakdown
        );
    }
}
