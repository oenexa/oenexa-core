package org.oenexa.admin.service.impl;

import lombok.extern.slf4j.Slf4j;
import org.oenexa.admin.dto.AdminKycDecisionResponse;
import org.oenexa.admin.dto.AdminKycReviewRequest;
import org.oenexa.admin.service.AdminKycService;
import org.oenexa.common.constant.KycStatus;
import org.oenexa.common.util.CryptoUtils;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Administrative KYC manual escalation and compliance override workflow service.
 */
@Slf4j
@Service
public class AdminKycServiceImpl implements AdminKycService {

    private final Map<String, List<AdminKycDecisionResponse>> reviewHistoryByCustomer = new ConcurrentHashMap<>();

    @Override
    public AdminKycDecisionResponse submitReviewDecision(AdminKycReviewRequest request) {
        if (request == null || request.customerId() == null || request.customerId().isBlank()
                || request.reviewerId() == null || request.reviewerId().isBlank()
                || request.decisionReason() == null || request.decisionReason().isBlank()
                || request.targetStatus() == null) {
            throw new IllegalArgumentException("customerId, targetStatus, reviewerId, and decisionReason are required");
        }
        String customerId = request.customerId().trim();
        AdminKycDecisionResponse decision = new AdminKycDecisionResponse(
                "KYC-REV-" + CryptoUtils.generateUuid().substring(0, 8).toUpperCase(),
                customerId,
                request.targetStatus(),
                request.reviewerId().trim(),
                request.decisionReason().trim(),
                Instant.now()
        );
        reviewHistoryByCustomer.computeIfAbsent(customerId, k -> new CopyOnWriteArrayList<>()).add(decision);
        log.info("Admin KYC review recorded: customerId={}, status={}, reviewer={}",
                customerId, decision.status(), decision.reviewerId());
        return decision;
    }

    @Override
    public List<AdminKycDecisionResponse> getReviewHistory(String customerId) {
        if (customerId == null || customerId.isBlank()) {
            throw new IllegalArgumentException("customerId must not be blank");
        }
        return List.copyOf(reviewHistoryByCustomer.getOrDefault(customerId.trim(), List.of()));
    }
}
