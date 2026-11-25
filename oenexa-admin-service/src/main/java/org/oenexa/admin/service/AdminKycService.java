package org.oenexa.admin.service;

import org.oenexa.admin.dto.AdminKycDecisionResponse;
import org.oenexa.admin.dto.AdminKycReviewRequest;

import java.util.List;

public interface AdminKycService {
    AdminKycDecisionResponse submitReviewDecision(AdminKycReviewRequest request);
    List<AdminKycDecisionResponse> getReviewHistory(String customerId);
}
