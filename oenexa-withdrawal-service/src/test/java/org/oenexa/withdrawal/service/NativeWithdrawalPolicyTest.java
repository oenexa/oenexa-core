package org.oenexa.withdrawal.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.oenexa.withdrawal.dto.AdminReviewWithdrawalRequest;
import org.oenexa.withdrawal.dto.RequestWithdrawalDto;
import org.oenexa.withdrawal.entity.WithdrawalEntity;
import org.oenexa.withdrawal.entity.WithdrawalStatus;
import org.oenexa.withdrawal.kafka.FakeWithdrawalEventPublisher;
import org.oenexa.withdrawal.repository.WithdrawalRepository;
import org.oenexa.withdrawal.repository.WithdrawalWhitelistRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NativeWithdrawalPolicyTest {
    private static final String ADDRESS = "0x" + "a".repeat(64);
    private final String owner = UUID.randomUUID().toString();
    private final FakeWithdrawalEventPublisher events = new FakeWithdrawalEventPublisher();
    @Autowired private WithdrawalRepository repository;
    @Autowired private WithdrawalWhitelistRepository whitelist;
    @Autowired private CustodyWithdrawalExecutionService custody;

    @ParameterizedTest
    @CsvSource({"' onxc ',ETHEREUM,10", "ETH,' oenexa ',10", "USDT,ONXC,25000",
            "BTC,oenexa_pqc,1", "ETH,oenexa_shielded,10"})
    @DisplayName("Given a native asset or network, When a withdrawal is requested, Then neither a record nor a lifecycle event is created")
    void deniesRequestsBeforeRouting(String asset, String network, BigDecimal amount) {
        // Given
        var service = new WithdrawalServiceImpl(repository, whitelist, events);
        var request = new RequestWithdrawalDto(owner, asset, network, ADDRESS, amount, "123456");

        // When
        var denied = assertThrows(ResponseStatusException.class, () -> service.requestWithdrawal(request));

        // Then
        assertEquals(HttpStatus.BAD_REQUEST, denied.getStatusCode());
        assertTrue(repository.findByUserId(owner).isEmpty());
        assertTrue(events.getPublishedEvents().isEmpty());
    }

    @Test
    @DisplayName("Given a pending native withdrawal, When an admin tries to approve, Then it remains pending and can still be rejected")
    void preservesPendingWithdrawalAndAllowsRejection() {
        // Given
        var service = new WithdrawalServiceImpl(repository, whitelist, events);
        var pending = new WithdrawalEntity();
        pending.setId(UUID.randomUUID().toString());
        pending.setUserId(owner);
        pending.setAsset("ONXC");
        pending.setNetwork("OENEXA");
        pending.setDestinationAddress(ADDRESS);
        pending.setAmount(BigDecimal.TEN);
        pending.setNetAmount(BigDecimal.TEN);
        pending.setFee(BigDecimal.ZERO);
        pending.setStatus(WithdrawalStatus.PENDING_ADMIN_APPROVAL);
        pending.setRequiresAdminApproval(true);
        var saved = repository.saveAndFlush(pending);
        var approve = new AdminReviewWithdrawalRequest("reviewer", "APPROVE", null);

        // When
        var denied = assertThrows(ResponseStatusException.class, () -> service.adminReview(saved.getId(), approve));

        // Then
        assertEquals(HttpStatus.BAD_REQUEST, denied.getStatusCode());
        assertEquals(WithdrawalStatus.PENDING_ADMIN_APPROVAL, saved.getStatus());
        assertNull(saved.getAdminApprovedBy());
        assertNull(saved.getTxHash());
        assertTrue(events.getPublishedEvents().isEmpty());
        var reject = new AdminReviewWithdrawalRequest("reviewer", "REJECT", "Native settlement unavailable");
        assertEquals(WithdrawalStatus.REJECTED, service.adminReview(saved.getId(), reject).status());
    }

    @Test
    @DisplayName("Given a native network in dry-run mode, When custody is called directly, Then it cannot manufacture a completion hash")
    void deniesDirectExecution() {
        // Given
        assertFalse(custody.isLiveBroadcastEnabled());

        // When
        var denied = assertThrows(ResponseStatusException.class,
                () -> custody.executeWithdrawal(" onxc ", ADDRESS, BigDecimal.TEN));

        // Then
        assertEquals(HttpStatus.BAD_REQUEST, denied.getStatusCode());
    }
}
