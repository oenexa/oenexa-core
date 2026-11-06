package org.oenexa.compliance.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.BlockchainRiskCategory;
import org.oenexa.common.constant.ComplianceDecision;
import org.oenexa.common.constant.KycVerificationLevel;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.common.dto.ComplianceEvaluationResult;
import org.oenexa.compliance.dto.GatekeeperEvaluationDto;
import org.oenexa.compliance.dto.GoldenRuleEvaluationRequest;
import org.oenexa.compliance.service.ComplianceGatekeeperService;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ComplianceGatekeeperControllerTest {

    private FakeComplianceGatekeeperService service;
    private ComplianceGatekeeperController controller;

    @BeforeEach
    void setUp() {
        service = new FakeComplianceGatekeeperService();
        controller = new ComplianceGatekeeperController(service);
    }

    @Test
    @DisplayName("Given valid evaluation request, When evaluateAccess called, Then approved response returned")
    void testEvaluateAccess() {
        GoldenRuleEvaluationRequest request = new GoldenRuleEvaluationRequest(
                "c-gate-1", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null
        );
        ResponseEntity<ApiResponse<ComplianceEvaluationResult>> resp = controller.evaluateAccess(request);

        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().isSuccess()).isTrue();
        assertThat(resp.getBody().getData().approved()).isTrue();
    }

    @Test
    @DisplayName("Given assess request for approved and rejected cases, When assessAccess called, Then correct messages and results returned")
    void testAssessAccess() {
        // Approved assess
        GoldenRuleEvaluationRequest reqApp = new GoldenRuleEvaluationRequest(
                "c-app", "TRADING", new BigDecimal("100.00"), "USD", null, null, null, null
        );
        ResponseEntity<ApiResponse<ComplianceEvaluationResult>> resApp = controller.assessAccess(reqApp);
        assertThat(resApp.getBody().getMessage()).contains("APPROVED");
        assertThat(resApp.getBody().getData().approved()).isTrue();

        // Rejected assess
        service.shouldApprove = false;
        GoldenRuleEvaluationRequest reqRej = new GoldenRuleEvaluationRequest(
                "c-rej", "WITHDRAWAL", new BigDecimal("100.00"), "USD", null, null, null, null
        );
        ResponseEntity<ApiResponse<ComplianceEvaluationResult>> resRej = controller.assessAccess(reqRej);
        assertThat(resRej.getBody().getMessage()).contains("REJECTED");
        assertThat(resRej.getBody().getData().approved()).isFalse();
    }

    @Test
    @DisplayName("Given customerId, When getHistory called, Then evaluation history returned")
    void testGetHistory() {
        ResponseEntity<ApiResponse<List<GatekeeperEvaluationDto>>> resp = controller.getHistory("c-hist");

        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().isSuccess()).isTrue();
        assertThat(resp.getBody().getData()).hasSize(1);
        assertThat(resp.getBody().getData().get(0).customerId()).isEqualTo("c-hist");
    }

    static class FakeComplianceGatekeeperService implements ComplianceGatekeeperService {
        boolean shouldApprove = true;

        @Override
        public ComplianceEvaluationResult evaluateAccess(GoldenRuleEvaluationRequest request) {
            return assessAccess(request);
        }

        @Override
        public ComplianceEvaluationResult assessAccess(GoldenRuleEvaluationRequest request) {
            if (shouldApprove) {
                return ComplianceEvaluationResult.approved(
                        "EVAL-CTRL", request.customerId(), "CORR-CTRL", 900,
                        KycVerificationLevel.L2_VERIFIED, "SIG-CTRL"
                );
            } else {
                return ComplianceEvaluationResult.rejected(
                        "EVAL-CTRL", request.customerId(), "CORR-CTRL", 250,
                        KycVerificationLevel.L2_VERIFIED, List.of("TEST_VIOLATION"), "SIG-CTRL"
                );
            }
        }

        @Override
        public List<GatekeeperEvaluationDto> getEvaluationsByCustomer(String customerId) {
            return List.of(new GatekeeperEvaluationDto(
                    "EVAL-HIST-1", customerId, "CORR-HIST", "TRADING", new BigDecimal("100.00"),
                    "USD", null, null, null, true, ComplianceDecision.APPROVED, 900,
                    TrustTier.TRUSTED, KycVerificationLevel.L2_VERIFIED, true, true, 50, 50,
                    BlockchainRiskCategory.LOW, List.of(), "SIG-HIST", LocalDateTime.now()
            ));
        }
    }
}
