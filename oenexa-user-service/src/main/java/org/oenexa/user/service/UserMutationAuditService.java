package org.oenexa.user.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Emits correlated audit records on all {@code oenexa-user-service} profile and preference mutations.
 */
@Service
public class UserMutationAuditService {

    public static final String CORRELATION_ID_KEY = "correlationId";
    private static final Logger log = LoggerFactory.getLogger(UserMutationAuditService.class);

    public record MutationAuditRecord(
            String correlationId,
            UUID userId,
            String action,
            Instant occurredAt
    ) {}

    private final List<MutationAuditRecord> recentRecords = new CopyOnWriteArrayList<>();

    public MutationAuditRecord recordMutation(UUID userId, String action) {
        String existing = MDC.get(CORRELATION_ID_KEY);
        String correlationId = (existing == null || existing.isBlank())
                ? UUID.randomUUID().toString()
                : existing.trim();

        MutationAuditRecord record = new MutationAuditRecord(correlationId, userId, action, Instant.now());
        recentRecords.add(record);
        log.info("User mutation audit: correlationId={}, userId={}, action={}", correlationId, userId, action);
        return record;
    }

    public List<MutationAuditRecord> getRecentRecords() {
        return List.copyOf(recentRecords);
    }
}
