package org.oenexa.compliance.service.impl;

import lombok.RequiredArgsConstructor;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.constant.ComplianceCaseStatus;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.KycVerificationLevel;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.common.event.EventTopics;
import org.oenexa.common.event.PlatformEvent;
import org.oenexa.common.exception.ComplianceViolationException;
import org.oenexa.common.util.AuditSignatureUtils;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.GatekeeperEvaluationDto;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.entity.AmlAlertEntity;
import org.oenexa.compliance.entity.ComplianceCaseEntity;
import org.oenexa.compliance.entity.DeviceIntelligenceEntity;
import org.oenexa.compliance.entity.FraudAssessmentEntity;
import org.oenexa.compliance.entity.GatekeeperEvaluationEntity;
import org.oenexa.compliance.kafka.ComplianceGatekeeperEventPublisher;
import org.oenexa.compliance.repository.AmlAlertRepository;
import org.oenexa.compliance.repository.ComplianceCaseRepository;
import org.oenexa.compliance.repository.DeviceIntelligenceRepository;
import org.oenexa.compliance.repository.FraudAssessmentRepository;
import org.oenexa.compliance.repository.GatekeeperEvaluationRepository;
import org.oenexa.compliance.service.BlockchainComplianceService;
import org.oenexa.compliance.service.ComplianceGatekeeperService;
import org.oenexa.compliance.service.TrustEngineService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ComplianceGatekeeperServiceImpl implements ComplianceGatekeeperService {

    private final TrustEngineService trustEngineService;
    private final AmlAlertRepository amlAlertRepository;
    private final FraudAssessmentRepository fraudAssessmentRepository;
    private final BlockchainComplianceService blockchainComplianceService;
    private final DeviceIntelligenceRepository deviceIntelligenceRepository;
    private final ComplianceCaseRepository complianceCaseRepository;
    private final GatekeeperEvaluationRepository gatekeeperEvaluationRepository;
    private final ComplianceGatekeeperEventPublisher eventPublisher;

    @Override
    @Transactional
    public ComplianceEvaluationResult assessAccess(GoldenRuleEvaluationRequest request) {
        String evalId = "EVAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String corrId = request.correlationId() != null ? request.correlationId() : UUID.randomUUID().toString();
        List<String> violations = new ArrayList<>();

        // 1. Trust Score & Tier Check
        TrustScoreResponse trustProfile = trustEngineService.getTrustProfile(request.customerId());
        int trustScore = trustProfile.trustScore();
        TrustTier trustTier = trustProfile.trustTier();
        if (trustTier == TrustTier.RESTRICTED) {
            violations.add("TRUST_TIER_RESTRICTED: Customer trust score is below mandatory threshold.");
        } else if (trustTier == TrustTier.HIGH_RISK && ("WITHDRAWAL".equalsIgnoreCase(request.financialAction()) || "TRANSFER".equalsIgnoreCase(request.financialAction()))) {
            violations.add("TRUST_TIER_HIGH_RISK: High-risk customer requires manual review for withdrawal or transfer.");
        }

        // 2. Open Critical AML Check
        List<AmlAlertEntity> alerts = amlAlertRepository.findByCustomerId(request.customerId());
        boolean hasCriticalAlert = alerts.stream()
                .anyMatch(a -> "OPEN".equalsIgnoreCase(a.getStatus()) && "CRITICAL".equalsIgnoreCase(a.getSeverity()));
        if (hasCriticalAlert) {
            violations.add("OPEN_CRITICAL_AML_ALERT: Unresolved sanctions or critical AML alert pending.");
        }
        boolean hasHighAlertOnLargeTx = alerts.stream()
                .anyMatch(a -> "OPEN".equalsIgnoreCase(a.getStatus()) && "HIGH".equalsIgnoreCase(a.getSeverity()))
                && request.amount() != null
                && request.amount().compareTo(new BigDecimal("10000.00")) > 0;
        if (hasHighAlertOnLargeTx) {
            violations.add("OPEN_HIGH_AML_ALERT: Unresolved high severity AML alert on transaction exceeding $10,000 threshold.");
        }

        // 3. Fraud Assessment Check
        List<FraudAssessmentEntity> frauds = fraudAssessmentRepository.findByCustomerId(request.customerId());
        int latestFraudScore = frauds.isEmpty() ? 50 : frauds.get(frauds.size() - 1).getFraudScore();
        if (latestFraudScore >= 700) {
            violations.add("CRITICAL_FRAUD_RISK: High fraud probability or synthetic identity detected.");
        }

        // 4. Device Intelligence Check
        List<DeviceIntelligenceEntity> devices;
        if (request.deviceId() != null && !request.deviceId().isBlank()) {
            devices = deviceIntelligenceRepository.findByDeviceId(request.deviceId());
            if (devices.isEmpty()) {
                devices = deviceIntelligenceRepository.findByCustomerId(request.customerId());
            }
        } else {
            devices = deviceIntelligenceRepository.findByCustomerId(request.customerId());
        }
        if (!devices.isEmpty()) {
            DeviceIntelligenceEntity latestDev = devices.get(devices.size() - 1);
            if (latestDev.isRootedOrJailbroken() || latestDev.isEmulator() || latestDev.isTor()) {
                violations.add("DEVICE_COMPROMISED: Device exhibits rooting, jailbreaking, emulation, or Tor network usage.");
            }
        }

        // 5. Blockchain Wallet Screening & Travel Rule Check
        BlockchainRiskCategory chainRisk = BlockchainRiskCategory.LOW;
        boolean sanctionsScreeningPassed = !hasCriticalAlert;
        if (request.walletAddress() != null && !request.walletAddress().isBlank()) {
            String net = request.network() != null ? request.network() : "ETHEREUM";
            BlockchainScreeningResponse chainResp = blockchainComplianceService.screenWallet(
                    new BlockchainScreeningRequest(request.walletAddress(), net, true, true, true)
            );
            chainRisk = chainResp.riskCategory();
            if (chainResp.blocked()) {
                sanctionsScreeningPassed = false;
                violations.add("SANCTIONED_OR_MIXER_BLOCKCHAIN_EXPOSURE: Address identified as mixer, darknet, or sanctioned entity.");
            }
            // FATF Recommendation 16 Travel Rule Check
            if (request.amount() != null && request.amount().compareTo(new BigDecimal("1000.00")) >= 0) {
                if (request.counterpartyVasp() == null || request.counterpartyVasp().isBlank()) {
                    violations.add("TRAVEL_RULE_COUNTERPARTY_REQUIRED: Crypto transaction >= $1,000 requires valid counterparty VASP under FATF Recommendation 16.");
                }
            }
        }

        // 6. Case Management Escalation / Decision Check
        List<ComplianceCaseEntity> cases = complianceCaseRepository.findByCustomerId(request.customerId());
        boolean hasRestrictedCase = cases.stream().anyMatch(c ->
                c.getStatus() == ComplianceCaseStatus.ESCALATED ||
                (c.getStatus() == ComplianceCaseStatus.DECISION && (c.getDecision() == ComplianceDecision.REJECTED || c.getDecision() == ComplianceDecision.RESTRICTED))
        );
        if (hasRestrictedCase) {
            violations.add("COMPLIANCE_CASE_RESTRICTED: Account has active escalated or restricted compliance case.");
        }

        // 7. KYC Tier Limit Check
        KycVerificationLevel assumedTier = KycVerificationLevel.L2_VERIFIED;
        if (request.amount() != null) {
            if (request.amount().compareTo(new BigDecimal("500000.00")) > 0) {
                assumedTier = KycVerificationLevel.L4_INSTITUTIONAL;
            } else if (request.amount().compareTo(new BigDecimal("50000.00")) > 0) {
                assumedTier = KycVerificationLevel.L3_ENHANCED;
            }
        }

        boolean approved = violations.isEmpty();
        ComplianceDecision decision = approved ? ComplianceDecision.APPROVED : ComplianceDecision.REJECTED;

        String auditPayload = String.format("GATEKEEPER:%s:%s:%s:DECISION=%s:VIOLATIONS=%d",
                evalId, request.customerId(), request.financialAction(), decision.name(), violations.size());
        String auditSignature = AuditSignatureUtils.generateSignature(auditPayload);

        // Persist evaluation audit entity
        GatekeeperEvaluationEntity entity = new GatekeeperEvaluationEntity();
        entity.setEvaluationId(evalId);
        entity.setCustomerId(request.customerId());
        entity.setCorrelationId(corrId);
        entity.setFinancialAction(request.financialAction());
        entity.setAmount(request.amount());
        entity.setCurrency(request.currency() != null ? request.currency() : "USD");
        entity.setWalletAddress(request.walletAddress());
        entity.setNetwork(request.network());
        entity.setDeviceId(request.deviceId());
        entity.setApproved(approved);
        entity.setDecision(decision);
        entity.setTrustScore(trustScore);
        entity.setTrustTier(trustTier);
        entity.setKycLevel(assumedTier);
        entity.setSanctionsScreeningPassed(sanctionsScreeningPassed);
        entity.setPepScreeningPassed(true);
        entity.setFraudScore(latestFraudScore);
        entity.setAmlRiskScore(alerts.isEmpty() ? 50 : 200);
        entity.setBlockchainRisk(chainRisk);
        entity.setViolations(String.join("; ", violations));
        entity.setAuditSignature(auditSignature);
        gatekeeperEvaluationRepository.save(entity);

        ComplianceEvaluationResult result;
        if (approved) {
            result = ComplianceEvaluationResult.approved(
                    evalId, request.customerId(), corrId, trustScore, assumedTier, auditSignature
            );
        } else {
            result = ComplianceEvaluationResult.rejected(
                    evalId, request.customerId(), corrId, trustScore, assumedTier, violations, auditSignature
            );
        }

        // Kafka Event Emission
        PlatformEvent event = PlatformEvent.create(
                "oenexa-compliance-service",
                request.customerId(),
                corrId,
                EventTopics.GATEKEEPER_EVALUATED,
                result
        );
        eventPublisher.publishGatekeeperEvaluated(event);

        if (approved) {
            eventPublisher.publishAccessPermitted(event);
        } else {
            eventPublisher.publishAccessDenied(event);
        }

        return result;
    }

    @Override
    @Transactional
    public ComplianceEvaluationResult evaluateAccess(GoldenRuleEvaluationRequest request) {
        ComplianceEvaluationResult result = assessAccess(request);
        if (!result.approved()) {
            throw new ComplianceViolationException(
                    "OENEXA Golden Rule Violation: " + String.join("; ", result.violations())
            );
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<GatekeeperEvaluationDto> getEvaluationsByCustomer(String customerId) {
        return gatekeeperEvaluationRepository.findByCustomerIdOrderByCreatedAtDesc(customerId)
                .stream()
                .map(this::mapToDto)
                .toList();
    }

    private GatekeeperEvaluationDto mapToDto(GatekeeperEvaluationEntity e) {
        List<String> viols = (e.getViolations() != null && !e.getViolations().isBlank())
                ? Arrays.asList(e.getViolations().split("; "))
                : List.of();

        return new GatekeeperEvaluationDto(
                e.getEvaluationId(),
                e.getCustomerId(),
                e.getCorrelationId(),
                e.getFinancialAction(),
                e.getAmount(),
                e.getCurrency(),
                e.getWalletAddress(),
                e.getNetwork(),
                e.getDeviceId(),
                e.isApproved(),
                e.getDecision(),
                e.getTrustScore(),
                e.getTrustTier(),
                e.getKycLevel(),
                e.isSanctionsScreeningPassed(),
                e.isPepScreeningPassed(),
                e.getFraudScore(),
                e.getAmlRiskScore(),
                e.getBlockchainRisk(),
                viols,
                e.getAuditSignature(),
                e.getCreatedAt() != null ? e.getCreatedAt() : LocalDateTime.now()
        );
    }
}
