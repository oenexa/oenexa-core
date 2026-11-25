package org.oenexa.compliance.service.impl;

import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.ComplianceAction;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationRequest;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationResponse;
import org.oenexa.compliance.entity.BlockchainScreeningEntity;
import org.oenexa.compliance.kafka.BlockchainComplianceEventPublisher;
import org.oenexa.compliance.repository.BlockchainScreeningRepository;
import org.oenexa.compliance.service.BlockchainComplianceService;
import org.oenexa.compliance.service.BlockchainRiskEngine;
import org.oenexa.compliance.service.TravelRuleEngine;
import org.oenexa.compliance.service.helper.ComplianceAuditSigner;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class BlockchainComplianceServiceImpl implements BlockchainComplianceService {

    private final BlockchainScreeningRepository blockchainScreeningRepository;
    private final BlockchainRiskEngine blockchainRiskEngine;
    private final TravelRuleEngine travelRuleEngine;
    private final BlockchainComplianceEventPublisher eventPublisher;
    private final ComplianceAuditSigner auditSigner;

    public BlockchainComplianceServiceImpl(
            BlockchainScreeningRepository blockchainScreeningRepository,
            BlockchainRiskEngine blockchainRiskEngine,
            TravelRuleEngine travelRuleEngine,
            BlockchainComplianceEventPublisher eventPublisher
    ) {
        this(blockchainScreeningRepository, blockchainRiskEngine, travelRuleEngine, eventPublisher, new ComplianceAuditSigner());
    }

    @Autowired
    public BlockchainComplianceServiceImpl(
            BlockchainScreeningRepository blockchainScreeningRepository,
            BlockchainRiskEngine blockchainRiskEngine,
            TravelRuleEngine travelRuleEngine,
            BlockchainComplianceEventPublisher eventPublisher,
            ComplianceAuditSigner auditSigner
    ) {
        this.blockchainScreeningRepository = blockchainScreeningRepository;
        this.blockchainRiskEngine = blockchainRiskEngine;
        this.travelRuleEngine = travelRuleEngine;
        this.eventPublisher = eventPublisher;
        this.auditSigner = auditSigner;
    }

    @Override
    @Transactional
    public BlockchainScreeningResponse screenWallet(BlockchainScreeningRequest request) {
        BlockchainRiskEngine.RiskEvaluationResult eval = blockchainRiskEngine.evaluate(request);

        BlockchainScreeningEntity entity = blockchainScreeningRepository
                .findByWalletAddressAndNetwork(request.walletAddress(), request.network())
                .orElseGet(() -> {
                    BlockchainScreeningEntity newEntity = new BlockchainScreeningEntity();
                    newEntity.setScreeningId("CHAIN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
                    newEntity.setWalletAddress(request.walletAddress());
                    newEntity.setNetwork(request.network());
                    return newEntity;
                });

        entity.setRiskScore(eval.riskScore());
        entity.setRiskCategory(eval.riskCategory());
        entity.setAction(eval.action());
        entity.setClusterType(eval.clusterType());
        entity.setDirectExposurePct(eval.directExposurePct());
        entity.setIndirectExposurePct(eval.indirectExposurePct());
        entity.setHopsCount(eval.hopsCount());
        entity.setHasSanctionExposure(eval.hasSanctionExposure());
        entity.setHasMixerExposure(eval.hasMixerExposure());
        entity.setHasDarknetExposure(eval.hasDarknetExposure());
        entity.setHasRansomwareExposure(eval.hasRansomwareExposure());
        entity.setBlocked(eval.blocked());
        entity.setClusterLabel(eval.clusterLabel());
        entity.setExposureBreakdown(eval.exposureBreakdown());
        entity.setCustomerId(request.customerId());
        entity.setUpdatedAt(LocalDateTime.now());

        String signature = computeHmacSignature(
                entity.getScreeningId() + "|" + entity.getWalletAddress() + "|" + entity.getRiskScore() + "|" + entity.getAction()
        );
        entity.setAuditSignature(signature);

        BlockchainScreeningEntity saved = blockchainScreeningRepository.save(entity);

        // Publish Kafka Events
        String customerId = request.customerId() != null ? request.customerId() : "ANONYMOUS";
        if (saved.isHasSanctionExposure()) {
            PlatformEvent sanctionEvent = PlatformEvent.create(
                    "BLOCKCHAIN_SANCTION_DETECTED",
                    customerId,
                    "SANCTION_DETECTED",
                    "Wallet " + saved.getWalletAddress() + " flagged for sanctions exposure: " + saved.getClusterLabel(),
                    Map.of(
                            "walletAddress", saved.getWalletAddress(),
                            "network", saved.getNetwork(),
                            "riskScore", saved.getRiskScore(),
                            "clusterLabel", saved.getClusterLabel()
                    )
            );
            eventPublisher.publishSanctionExposure(sanctionEvent);
        }

        PlatformEvent screenEvent = PlatformEvent.create(
                "BLOCKCHAIN_WALLET_SCREENED",
                customerId,
                "WALLET_SCREENED",
                "Screened wallet " + saved.getWalletAddress() + " on " + saved.getNetwork() + " - Score: " + saved.getRiskScore(),
                Map.of(
                        "walletAddress", saved.getWalletAddress(),
                        "network", saved.getNetwork(),
                        "riskScore", saved.getRiskScore(),
                        "riskCategory", saved.getRiskCategory().name(),
                        "action", saved.getAction().name()
                )
        );
        eventPublisher.publishWalletScreened(screenEvent);

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public OnChainTransactionEvaluationResponse evaluateTransaction(OnChainTransactionEvaluationRequest request) {
        BlockchainScreeningRequest fromReq = new BlockchainScreeningRequest(
                request.fromAddress(), request.network(), request.assetSymbol(),
                request.amount(), request.usdValue(), false, false, false, false, request.customerId()
        );
        BlockchainScreeningResponse fromScreen = screenWallet(fromReq);

        BlockchainScreeningRequest toReq = new BlockchainScreeningRequest(
                request.toAddress(), request.network(), request.assetSymbol(),
                request.amount(), request.usdValue(), false, false, false, false, request.customerId()
        );
        BlockchainScreeningResponse toScreen = screenWallet(toReq);

        int compositeScore = Math.max(fromScreen.riskScore(), toScreen.riskScore());
        BlockchainRiskCategory riskCategory = BlockchainRiskCategory.fromScore(compositeScore);

        List<String> reasons = new ArrayList<>();
        ComplianceAction action = ComplianceAction.ALLOW;

        if (fromScreen.blocked() || toScreen.blocked()) {
            action = (fromScreen.hasSanctionExposure() || toScreen.hasSanctionExposure())
                    ? ComplianceAction.BLOCK_WITHDRAWAL
                    : ComplianceAction.FREEZE_DEPOSIT;
            if (fromScreen.blocked()) {
                reasons.add("Originator address " + request.fromAddress() + " is flagged (" + fromScreen.clusterLabel() + ")");
            }
            if (toScreen.blocked()) {
                reasons.add("Beneficiary address " + request.toAddress() + " is flagged (" + toScreen.clusterLabel() + ")");
            }
        } else if (fromScreen.action() == ComplianceAction.REVIEW || toScreen.action() == ComplianceAction.REVIEW) {
            action = ComplianceAction.REVIEW;
            reasons.add("Transaction involves medium/high-risk on-chain counterparty requiring analyst review");
        } else {
            reasons.add("All on-chain counterparties passed automated screening");
        }

        boolean requiresTravelRule = travelRuleEngine.requiresTravelRule(request.usdValue());
        if (requiresTravelRule) {
            reasons.add(String.format("Transfer value $%.2f exceeds FATF Travel Rule threshold ($1,000.00)", request.usdValue()));
        }

        String evalId = "TXEVAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String signature = computeHmacSignature(evalId + "|" + request.transactionHash() + "|" + compositeScore + "|" + action.name());

        return new OnChainTransactionEvaluationResponse(
                evalId,
                request.transactionHash(),
                request.network(),
                fromScreen.riskScore(),
                toScreen.riskScore(),
                compositeScore,
                riskCategory,
                action,
                reasons,
                requiresTravelRule,
                requiresTravelRule ? "TR-" + request.transactionHash().substring(0, Math.min(8, request.transactionHash().length())) : null,
                signature,
                LocalDateTime.now()
        );
    }

    @Override
    @Transactional(readOnly = true)
    public BlockchainScreeningResponse getScreeningByWallet(String walletAddress) {
        return blockchainScreeningRepository
                .findTopByWalletAddressOrderByCreatedAtDesc(walletAddress)
                .map(this::mapToResponse)
                .orElseGet(() -> screenWallet(new BlockchainScreeningRequest(walletAddress, "ETH", false, false, false)));
    }

    private BlockchainScreeningResponse mapToResponse(BlockchainScreeningEntity entity) {
        return new BlockchainScreeningResponse(
                entity.getScreeningId(),
                entity.getWalletAddress(),
                entity.getNetwork(),
                entity.getRiskScore(),
                entity.getRiskCategory(),
                entity.getAction(),
                entity.getClusterType(),
                entity.getDirectExposurePct(),
                entity.getIndirectExposurePct(),
                entity.getHopsCount(),
                entity.isHasMixerExposure(),
                entity.isHasDarknetExposure(),
                entity.isHasSanctionExposure(),
                entity.isHasRansomwareExposure(),
                entity.isBlocked(),
                entity.getClusterLabel(),
                entity.getExposureBreakdown() != null ? entity.getExposureBreakdown() : "N/A",
                entity.getAuditSignature() != null ? entity.getAuditSignature() : "SIG-DEFAULT",
                entity.getUpdatedAt() != null ? entity.getUpdatedAt() : LocalDateTime.now()
        );
    }

    public String computeHmacSignature(String payload, String algorithm) {
        return auditSigner.sign(payload, algorithm);
    }

    public String computeHmacSignature(String payload) {
        return computeHmacSignature(payload, "HmacSHA256");
    }
}
