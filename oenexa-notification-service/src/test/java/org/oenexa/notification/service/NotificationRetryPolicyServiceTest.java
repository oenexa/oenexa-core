package org.oenexa.notification.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.notification.service.NotificationRetryPolicyService.RetryDecision;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("NotificationRetryPolicyService Dynamic Backoff & DLQ BDD Test Suite")
class NotificationRetryPolicyServiceTest {

    @Test
    @DisplayName("Given failed notification attempts, When evaluating retry policy, Then scales exponential backoff and routes to DLQ at max attempts")
    void givenFailedAttempts_whenEvaluatingRetry_thenComputesBackoffAndDlq() {
        // Given
        NotificationRetryPolicyService policy = new NotificationRetryPolicyService();

        // When / Then: attempt 0 -> 1s, attempt 1 -> 2s, attempt 2 -> 4s
        RetryDecision r0 = policy.evaluateRetry(0);
        RetryDecision r1 = policy.evaluateRetry(1);
        RetryDecision r2 = policy.evaluateRetry(2);
        RetryDecision dlq = policy.evaluateRetry(policy.getMaxAttempts());

        assertTrue(r0.shouldRetry());
        assertEquals(1000L, r0.delayMillis());
        assertEquals(2000L, r1.delayMillis());
        assertEquals(4000L, r2.delayMillis());
        assertFalse(r2.routeToDlq());

        assertFalse(dlq.shouldRetry());
        assertTrue(dlq.routeToDlq());
        assertEquals(policy.getDlqTopic(), dlq.dlqTopic());
        assertThrows(IllegalArgumentException.class, () -> policy.evaluateRetry(-1));
    }
}
