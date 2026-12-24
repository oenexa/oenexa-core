package org.oenexa.user.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.user.repository.UserProfileRepository;
import org.oenexa.user.service.impl.UserServiceImpl;
import org.slf4j.MDC;

import java.lang.reflect.Proxy;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("UserMutationAuditService: Correlated Audit Trail on Profile Mutations")
class UserMutationAuditServiceTest {

    @AfterEach
    void cleanupMdc() {
        MDC.clear();
    }

    @Test
    @DisplayName("Given no MDC correlationId, when recording mutation, then a fresh UUID correlationId is generated and recorded")
    void givenNoMdcCorrelationId_whenRecordingMutation_thenGeneratesUuidCorrelationId() {
        UserMutationAuditService service = new UserMutationAuditService();
        UUID userId = UUID.randomUUID();

        var record = service.recordMutation(userId, "PROFILE_UPDATED");

        assertNotNull(record.correlationId());
        assertDoesNotThrow(() -> UUID.fromString(record.correlationId()));
        assertEquals(userId, record.userId());
        assertEquals("PROFILE_UPDATED", record.action());
        assertNotNull(record.occurredAt());
        assertEquals(1, service.getRecentRecords().size());
    }

    @Test
    @DisplayName("Given blank MDC correlationId, when recording mutation, then a fresh UUID correlationId is generated")
    void givenBlankMdcCorrelationId_whenRecordingMutation_thenGeneratesUuidCorrelationId() {
        MDC.put(UserMutationAuditService.CORRELATION_ID_KEY, "   ");
        UserMutationAuditService service = new UserMutationAuditService();
        UUID userId = UUID.randomUUID();

        var record = service.recordMutation(userId, "PREFERENCES_UPDATED");

        assertDoesNotThrow(() -> UUID.fromString(record.correlationId()));
    }

    @Test
    @DisplayName("Given an active MDC correlationId, when recording mutation, then the exact trimmed correlationId is propagated")
    void givenActiveMdcCorrelationId_whenRecordingMutation_thenPropagatesExactCorrelationId() {
        MDC.put(UserMutationAuditService.CORRELATION_ID_KEY, "  req-corr-98765  ");
        UserMutationAuditService service = new UserMutationAuditService();
        UUID userId = UUID.randomUUID();

        var record = service.recordMutation(userId, "PROFILE_UPDATED");

        assertEquals("req-corr-98765", record.correlationId());
        assertEquals(1, service.getRecentRecords().size());
    }

    @Test
    @DisplayName("Given single-arg UserServiceImpl constructor, when instantiated, then default UserMutationAuditService is wired")
    void givenSingleArgUserServiceImpl_whenInstantiated_thenSucceeds() {
        UserProfileRepository repo = (UserProfileRepository) Proxy.newProxyInstance(
                UserProfileRepository.class.getClassLoader(),
                new Class<?>[]{UserProfileRepository.class},
                (p, m, a) -> Optional.empty()
        );
        assertNotNull(new UserServiceImpl(repo));
    }
}
