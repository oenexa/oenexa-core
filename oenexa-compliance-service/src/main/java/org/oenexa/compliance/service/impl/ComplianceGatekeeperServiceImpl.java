package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.constant.KycVerificationLevel;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.common.exception.ComplianceViolationException;
import org.oenexa.common.util.AuditSignatureUtils;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.repository.AmlAlertRepository;
import org.oenexa.compliance.repository.FraudAssessmentRepository;
import org.oenexa.compliance.service.BlockchainComplianceService;
import org.oenexa.compliance.service.ComplianceGatekeeperService;
import org.oenexa.compliance.service.TrustEngineService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ComplianceGatekeeperServiceImpl implements ComplianceGatekeeperService {

    private final TrustEngineService trustEngineService;
    private final AmlAlertRepository amlAlertRepository;
    private final FraudAssessmentRepository fraudAssessmentRepository;
    private final BlockchainComplianceService blockchainComplianceService;

    @Override
    @Transactional
    public ComplianceEvaluationResult evaluateAccess(GoldenRuleEvaluationRequest request) {
        String evalId = "EVAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String corrId = request.correlationId() != null ? request.correlationId() : UUID.randomUUID().toString();
        List<String> violations = new ArrayList<>();

        // 1. Trust Score & Tier Check
        TrustScoreResponse trustProfile = trustEngineService.getTrustProfile(request.customerId());
        int trustScore = trustProfile.trustScore();
        if (trustProfile.trustTier() == TrustTier.RESTRICTED) {
            violations.add("TRUST_TIER_RESTRICTED: Customer trust score is below mandatory threshold.");
        }

        // 2. Open Critical AML Check
        List<AmlAlertEntity> alerts = amlAlertRepository.findByCustomerId(request.customerId());
        boolean hasCriticalAlert = alerts.stream()
                .anyMatch(a -> "OPEN".equalsIgnoreCase(a.getStatus()) && "CRITICAL".equalsIgnoreCase(a.getSeverity()));
        if (hasCriticalAlert) {
            violations.add("OPEN_CRITICAL_AML_ALERT: Unresolved sanctions or critical AML alert pending.");
        }

        // 3. Fraud Assessment Check
        List<FraudAssessmentEntity> frauds = fraudAssessmentRepository.findByCustomerId(request.customerId());
        int latestFraudScore = frauds.isEmpty() ? 50 : frauds.get(frauds.size() - 1).getFraudScore();
        if (latestFraudScore >= 700) {
            violations.add("CRITICAL_FRAUD_RISK: High fraud probability or synthetic identity detected.");
        }

        // 4. Blockchain Wallet Screening Check
        BlockchainRiskCategory chainRisk = BlockchainRiskCategory.LOW;
        if (request.walletAddress() != null && !request.walletAddress().isBlank()) {
            String net = request.network() != null ? request.network() : "ETHEREUM";
            BlockchainScreeningResponse chainResp = blockchainComplianceService.screenWallet(
                    new BlockchainScreeningRequest(request.walletAddress(), net, true, true, true)
            );
            chainRisk = chainResp.riskCategory();
            if (chainResp.blocked()) {
                violations.add("SANCTIONED_OR_MIXER_BLOCKCHAIN_EXPOSURE: Address identified as mixer, darknet, or sanctioned entity.");
            }
        }

        // 5. KYC Tier Limit Check
        KycVerificationLevel assumedTier = KycVerificationLevel.L2_VERIFIED;
        if (request.amount() != null && request.amount().compareTo(new BigDecimal("50000.00")) > 0) {
            assumedTier = KycVerificationLevel.L3_ENHANCED;
        }

        String auditPayload = String.format("GATEKEEPER:%s:%s:%s:VIOLATIONS=%d",
                evalId, request.customerId(), request.financialAction(), violations.size());
        String auditSignature = AuditSignatureUtils.generateSignature(auditPayload);

        if (!violations.isEmpty()) {
            ComplianceEvaluationResult rejectedResult = ComplianceEvaluationResult.rejected(
                    evalId, request.customerId(), corrId, trustScore, assumedTier, violations, auditSignature
            );
            throw new ComplianceViolationException(
                    "OENEXA Golden Rule Violation: " + String.join("; ", violations)
            );
        }

        return ComplianceEvaluationResult.approved(
                evalId, request.customerId(), corrId, trustScore, assumedTier, auditSignature
        );
    }
}
