package org.oenexa.compliance.kafka;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.constant.TrustTier;
import org.oenexa.compliance.dto.TrustScoreRequest;
import org.oenexa.compliance.dto.TrustScoreResponse;
import org.oenexa.compliance.service.TrustEngineService;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class ComplianceEventConsumerTest {

    @Test
    @DisplayName("Given customer.created event map, When handleCustomerCreated is invoked, Then trust profile is initialized")
    void testHandleCustomerCreated() {
        // Given
        AtomicReference<TrustScoreRequest> captured = new AtomicReference<>();
        TrustEngineService fakeService = new TrustEngineService() {
            @Override
            public TrustScoreResponse evaluateAndRecordTrust(TrustScoreRequest request) {
                captured.set(request);
                return new TrustScoreResponse(
                        request.customerId(), 500, TrustTier.MEDIUM_RISK, 500, 500, 50, 50, 0, 500, 500, "sig", LocalDateTime.now()
                );
            }

            @Override
            public TrustScoreResponse getTrustProfile(String customerId) {
                return null;
            }

            @Override
            public TrustScoreResponse evaluateTrustDynamically(String customerId) {
                return null;
            }
        };

        ComplianceEventConsumer consumer = new ComplianceEventConsumer(fakeService);
        Map<String, Object> event = Map.of(
                "customerId", "cust-kafka-123",
                "email", "kafka@oenexa.com"
        );

        // When
        consumer.handleCustomerCreated(event);

        // Then
        assertThat(captured.get()).isNotNull();
        assertThat(captured.get().customerId()).isEqualTo("cust-kafka-123");
        assertThat(captured.get().identityScore()).isEqualTo(500);
    }
}
