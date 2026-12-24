package org.oenexa.notification.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Computes dynamic exponential retry backoff and dead-letter topic routing decisions
 * for failed notification deliveries (Email, SMS, Push, Webhook).
 */
@Service
public class NotificationRetryPolicyService {

    @Value("${oenexa.notification.retry.max-attempts:5}")
    private int maxAttempts = 5;

    @Value("${oenexa.notification.retry.initial-backoff-ms:1000}")
    private long initialBackoffMs = 1000L;

    @Value("${oenexa.notification.retry.backoff-multiplier:2.0}")
    private double backoffMultiplier = 2.0;

    @Value("${oenexa.notification.retry.max-backoff-ms:60000}")
    private long maxBackoffMs = 60_000L;

    @Value("${oenexa.notification.retry.dlq-topic:notification.delivery.dlq}")
    private String dlqTopic = "notification.delivery.dlq";

    public record RetryDecision(
            boolean shouldRetry,
            long delayMillis,
            boolean routeToDlq,
            String dlqTopic
    ) {}

    public RetryDecision evaluateRetry(int currentAttempt) {
        if (currentAttempt < 0) {
            throw new IllegalArgumentException("currentAttempt must not be negative");
        }
        if (currentAttempt >= maxAttempts) {
            return new RetryDecision(false, 0L, true, dlqTopic);
        }
        double computed = initialBackoffMs * Math.pow(backoffMultiplier, currentAttempt);
        long boundedDelay = Math.min(maxBackoffMs, Math.max(initialBackoffMs, (long) computed));
        return new RetryDecision(true, boundedDelay, false, null);
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public String getDlqTopic() {
        return dlqTopic;
    }
}
