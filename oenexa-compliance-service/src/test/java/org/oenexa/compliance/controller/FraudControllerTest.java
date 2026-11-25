package org.oenexa.compliance.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.FraudType;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationRequest;
import org.oenexa.compliance.dto.AccountTakeoverEvaluationResponse;
import org.oenexa.compliance.dto.FraudAction;
import org.oenexa.compliance.dto.FraudRiskTier;
import org.oenexa.compliance.dto.FraudScreeningRequest;
import org.oenexa.compliance.dto.FraudScreeningResponse;
import org.oenexa.compliance.dto.TransactionFraudEvaluationRequest;
import org.oenexa.compliance.dto.TransactionFraudEvaluationResponse;
import org.oenexa.compliance.service.FraudDetectionService;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FraudControllerTest {

    private FakeFraudDetectionService fakeService;
    private FraudController controller;

    @BeforeEach
    void setUp() {
        fakeService = new FakeFraudDetectionService();
        controller = new FraudController(fakeService);
    }

    @Test
    @DisplayName("Given valid screen request, When screenForFraud called, Then success response returned")
    void testScreenForFraud() {
        FraudScreeningRequest request = new FraudScreeningRequest(
                "c-1", "user@oenexa.com", "1.1.1.1", "fp-1", false, false, false, false
        );

        ResponseEntity<ApiResponse<FraudScreeningResponse>> response = controller.screenForFraud(request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().customerId()).isEqualTo("c-1");
    }

    @Test
    @DisplayName("Given customer ID, When getAssessments called, Then customer assessments returned")
    void testGetAssessments() {
        ResponseEntity<ApiResponse<List<FraudScreeningResponse>>> response = controller.getAssessments("c-1");

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData()).hasSize(1);
    }

    @Test
    @DisplayName("Given valid transaction evaluation request, When evaluateTransactionFraud called, Then response returned")
    void testEvaluateTransactionFraud() {
        TransactionFraudEvaluationRequest request = new TransactionFraudEvaluationRequest(
                "c-1", "tx-1", new BigDecimal("100.00"), "USD", "PAYMENT", "1.1.1.1", "fp-1", "US", "US"
        );

        ResponseEntity<ApiResponse<TransactionFraudEvaluationResponse>> response = controller.evaluateTransactionFraud(request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().transactionId()).isEqualTo("tx-1");
        assertThat(response.getBody().getData().fraudScore()).isEqualTo(50);
    }

    @Test
    @DisplayName("Given valid ATO request, When evaluateAccountTakeover called, Then response returned")
    void testEvaluateAccountTakeover() {
        AccountTakeoverEvaluationRequest request = new AccountTakeoverEvaluationRequest(
                "c-1", "1.1.1.1", "fp-1", false, false, "GENERAL"
        );

        ResponseEntity<ApiResponse<AccountTakeoverEvaluationResponse>> response = controller.evaluateAccountTakeover(request);

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().customerId()).isEqualTo("c-1");
    }

    @Test
    @DisplayName("Given assessment ID, When getAssessmentById called, Then response returned")
    void testGetAssessmentById() {
        ResponseEntity<ApiResponse<TransactionFraudEvaluationResponse>> response = controller.getAssessmentById("FRAUD-123");

        assertThat(response.getStatusCode().is2xxSuccessful()).isTrue();
        assertThat(response.getBody().isSuccess()).isTrue();
        assertThat(response.getBody().getData().assessmentId()).isEqualTo("FRAUD-123");
    }

    // --- Fake Service Implementation ---

    public static class FakeFraudDetectionService implements FraudDetectionService {
        @Override
        public FraudScreeningResponse screenForFraud(FraudScreeningRequest request) {
            return new FraudScreeningResponse(
                    "F-1", request.customerId(), 50, FraudType.TRANSACTION_FRAUD,
                    false, false, false, false, "ALLOW", "", LocalDateTime.now()
            );
        }

        @Override
        public List<FraudScreeningResponse> getAssessmentsByCustomer(String customerId) {
            return List.of(new FraudScreeningResponse(
                    "F-1", customerId, 50, FraudType.TRANSACTION_FRAUD,
                    false, false, false, false, "ALLOW", "", LocalDateTime.now()
            ));
        }

        @Override
        public TransactionFraudEvaluationResponse evaluateTransactionFraud(TransactionFraudEvaluationRequest request) {
            return new TransactionFraudEvaluationResponse(
                    "F-TX-1", request.customerId(), request.transactionId(), 50,
                    FraudRiskTier.LOW, FraudAction.ALLOW, FraudType.TRANSACTION_FRAUD,
                    List.of(), Map.of(), "SIG-1", LocalDateTime.now()
            );
        }

        @Override
        public AccountTakeoverEvaluationResponse evaluateAccountTakeover(AccountTakeoverEvaluationRequest request) {
            return new AccountTakeoverEvaluationResponse(
                    "F-ATO-1", request.customerId(), 50,
                    FraudRiskTier.LOW, FraudAction.ALLOW, false,
                    List.of(), "SIG-2", LocalDateTime.now()
            );
        }

        @Override
        public TransactionFraudEvaluationResponse getAssessmentById(String assessmentId) {
            return new TransactionFraudEvaluationResponse(
                    assessmentId, "c-1", "tx-1", 50,
                    FraudRiskTier.LOW, FraudAction.ALLOW, FraudType.TRANSACTION_FRAUD,
                    List.of(), Map.of(), "SIG-1", LocalDateTime.now()
            );
        }
    }
}
