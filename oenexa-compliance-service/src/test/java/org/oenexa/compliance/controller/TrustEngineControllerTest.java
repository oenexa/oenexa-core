package org.oenexa.compliance.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.service.TrustEngineService;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class TrustEngineControllerTest {

    private FakeTrustEngineService service;
    private TrustEngineController controller;

    @BeforeEach
    void setUp() {
        service = new FakeTrustEngineService();
        controller = new TrustEngineController(service);
    }

    @Test
    @DisplayName("Given valid trust request, When evaluateTrust called, Then success response returned")
    void testEvaluateTrust() {
        TrustScoreRequest request = new TrustScoreRequest("c-10", 900, 900, 50, 50, 0, 900, 900, 0, 900, 365);
        ResponseEntity<ApiResponse<TrustScoreResponse>> resp = controller.evaluateTrust(request);

        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().isSuccess()).isTrue();
        assertThat(resp.getBody().getData().customerId()).isEqualTo("c-10");
        assertThat(resp.getBody().getData().trustScore()).isEqualTo(950);
    }

    @Test
    @DisplayName("Given customerId, When evaluateTrustDynamically called, Then dynamic evaluation response returned")
    void testEvaluateTrustDynamically() {
        ResponseEntity<ApiResponse<TrustScoreResponse>> resp = controller.evaluateTrustDynamically("c-dyn");

        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().isSuccess()).isTrue();
        assertThat(resp.getBody().getData().customerId()).isEqualTo("c-dyn");
        assertThat(resp.getBody().getData().trustTier()).isEqualTo(TrustTier.TRUSTED);
    }

    @Test
    @DisplayName("Given customerId, When getTrustProfile called, Then profile returned")
    void testGetTrustProfile() {
        ResponseEntity<ApiResponse<TrustScoreResponse>> resp = controller.getTrustProfile("c-profile");

        assertThat(resp.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(resp.getBody().isSuccess()).isTrue();
        assertThat(resp.getBody().getData().customerId()).isEqualTo("c-profile");
    }

    static class FakeTrustEngineService implements TrustEngineService {
        @Override
        public TrustScoreResponse evaluateAndRecordTrust(TrustScoreRequest request) {
            return new TrustScoreResponse(
                    request.customerId(), 950, TrustTier.TRUSTED, request.identityScore(),
                    request.deviceScore(), request.fraudScore(), request.riskScore(),
                    request.amlScore(), request.behavioralScore(), request.complianceScore(),
                    request.blockchainRiskScore(), request.kybScore(), request.accountVintageDays(),
                    "SIG-TEST", LocalDateTime.now()
            );
        }

        @Override
        public TrustScoreResponse getTrustProfile(String customerId) {
            return new TrustScoreResponse(
                    customerId, 800, TrustTier.LOW_RISK, 800, 800, 50, 50, 0,
                    800, 800, 0, 800, 100, "SIG-PROF", LocalDateTime.now()
            );
        }

        @Override
        public TrustScoreResponse evaluateTrustDynamically(String customerId) {
            return new TrustScoreResponse(
                    customerId, 920, TrustTier.TRUSTED, 900, 900, 50, 50, 0,
                    900, 900, 0, 900, 200, "SIG-DYN", LocalDateTime.now()
            );
        }
    }
}
