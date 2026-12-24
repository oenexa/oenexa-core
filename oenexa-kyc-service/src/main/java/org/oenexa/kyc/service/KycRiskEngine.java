package org.oenexa.kyc.service;

import org.oenexa.kyc.entity.KycRiskAssessmentEntity;
import org.oenexa.kyc.entity.RiskBand;
import org.oenexa.kyc.repository.KycRiskAssessmentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class KycRiskEngine {

    private Set<String> highRiskJurisdictions = Set.of("IR", "KP", "SY", "CU", "RU");
    private Set<String> greyListJurisdictions = Set.of("MM", "YE", "VE", "SS", "CD");

    @Value("${oenexa.kyc.risk.high-risk-jurisdictions:IR,KP,SY,CU,RU}")
    public void setHighRiskJurisdictions(String csv) {
        if (csv != null && !csv.isBlank()) {
            this.highRiskJurisdictions = Arrays.stream(csv.split(","))
                    .map(s -> s.trim().toUpperCase())
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toSet());
        }
    }

    @Value("${oenexa.kyc.risk.grey-list-jurisdictions:MM,YE,VE,SS,CD}")
    public void setGreyListJurisdictions(String csv) {
        if (csv != null && !csv.isBlank()) {
            this.greyListJurisdictions = Arrays.stream(csv.split(","))
                    .map(s -> s.trim().toUpperCase())
                    .filter(s -> !s.isEmpty())
                    .collect(Collectors.toSet());
        }
    }

    private final KycRiskAssessmentRepository riskAssessmentRepository;

    public KycRiskEngine(KycRiskAssessmentRepository riskAssessmentRepository) {
        this.riskAssessmentRepository = riskAssessmentRepository;
    }

    @Transactional
    public KycRiskAssessmentEntity assessRisk(
            UUID customerId,
            String countryCode,
            String productType,
            String channel,
            boolean isTorOrVpn,
            boolean isPep,
            boolean isSanctioned,
            int transactionVelocityScore
    ) {
        int jurisdictionRisk = calculateJurisdictionRisk(countryCode);
        int productRisk = calculateProductRisk(productType);
        int channelRisk = calculateChannelRisk(channel);
        int velocityRisk = Math.min(1000, Math.max(0, transactionVelocityScore));
        int anonymityRisk = isTorOrVpn ? 850 : 100;
        int pepRisk = isPep ? 850 : 50;
        int sanctionsRisk = isSanctioned ? 1000 : 0;

        double weightedTotal = (jurisdictionRisk * 0.20)
                + (productRisk * 0.15)
                + (channelRisk * 0.10)
                + (velocityRisk * 0.10)
                + (anonymityRisk * 0.15)
                + (pepRisk * 0.15)
                + (sanctionsRisk * 0.15);

        int totalScore = (int) Math.round(Math.min(1000.0, Math.max(0.0, weightedTotal)));
        RiskBand band = RiskBand.fromScore(totalScore);

        KycRiskAssessmentEntity assessment = new KycRiskAssessmentEntity();
        assessment.setCustomerId(customerId);
        assessment.setJurisdictionRiskScore(jurisdictionRisk);
        assessment.setProductRiskScore(productRisk);
        assessment.setChannelRiskScore(channelRisk);
        assessment.setTransactionVelocityRiskScore(velocityRisk);
        assessment.setAnonymityRiskScore(anonymityRisk);
        assessment.setPepRiskScore(pepRisk);
        assessment.setSanctionsRiskScore(sanctionsRisk);
        assessment.setTotalRiskScore(totalScore);
        assessment.setRiskBand(band);

        return riskAssessmentRepository.save(assessment);
    }

    public int calculateJurisdictionRisk(String countryCode) {
        if (countryCode == null) {
            return 500;
        }
        String normalized = countryCode.trim().toUpperCase();
        if (highRiskJurisdictions.contains(normalized)) {
            return 950;
        }
        if (greyListJurisdictions.contains(normalized)) {
            return 650;
        }
        return 100;
    }

    public int calculateProductRisk(String productType) {
        if (productType == null) {
            return 250;
        }
        String normalized = productType.trim().toUpperCase();
        if ("DERIVATIVES".equals(normalized) || "FUTURES".equals(normalized)) {
            return 600;
        }
        if ("PRIVACY_COIN".equals(normalized) || "OTC".equals(normalized)) {
            return 850;
        }
        return 200;
    }

    public int calculateChannelRisk(String channel) {
        if (channel == null) {
            return 200;
        }
        String normalized = channel.trim().toUpperCase();
        if ("API".equals(normalized)) {
            return 450;
        }
        if ("BROKER".equals(normalized) || "THIRD_PARTY".equals(normalized)) {
            return 750;
        }
        return 150;
    }
}
