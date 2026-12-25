package org.oenexa.withdrawal.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.oenexa.withdrawal.controller.WithdrawalController;
import org.oenexa.withdrawal.dto.AddWhitelistRequest;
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
    @DisplayName("Given no custody signer, When a withdrawal would auto-approve, Then no transaction or success event is fabricated")
    void requiresCustodyBeforeCompletion() {
        // Given
        var service = new WithdrawalServiceImpl(repository, whitelist, events);
        var request = new RequestWithdrawalDto(owner, "USDT", "TRC20", "T" + "a".repeat(33), BigDecimal.TEN, "123456");

        // When
        var rejected = assertThrows(IllegalStateException.class, () -> service.requestWithdrawal(request));

        // Then
        assertTrue(rejected.getMessage().contains("custody"));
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
        assertThrows(IllegalStateException.class, () -> service.adminReview(saved.getId(), approve));
    }

    @Test
    @DisplayName("Given a fee equal to the amount, When a withdrawal is requested, Then no withdrawal or event is created")
    void deniesZeroNetAmount() {
        // Given
        var service = new WithdrawalServiceImpl(repository, whitelist, events, custody);
        service.updateAssetWithdrawalFee("USDT", BigDecimal.ONE);
        var request = new RequestWithdrawalDto(owner, "USDT", "TRC20", ADDRESS, BigDecimal.ONE, "123456");

        // When
        var denied = assertThrows(IllegalArgumentException.class, () -> service.requestWithdrawal(request));

        // Then
        assertTrue(denied.getMessage().contains("network fee"));
        assertTrue(repository.findByUserId(owner).isEmpty());
        assertTrue(events.getPublishedEvents().isEmpty());
    }

    @Test
    @DisplayName("Given an unknown withdrawal, When read or reviewed, Then neither operation succeeds")
    void deniesUnknownReview() {
        // Given
        var service = new WithdrawalServiceImpl(repository, whitelist, events, custody);
        var approve = new AdminReviewWithdrawalRequest("reviewer", "APPROVE", null);

        // When
        var read = assertThrows(IllegalArgumentException.class, () -> service.getWithdrawal(owner));
        var review = assertThrows(IllegalArgumentException.class, () -> service.adminReview(owner, approve));

        // Then
        assertEquals(read.getMessage(), review.getMessage());
        assertTrue(events.getPublishedEvents().isEmpty());
    }

    @Test
    @DisplayName("Given an active whitelist entry, When removed, Then it is retained as inactive")
    void retainsWhitelistHistory() {
        // Given
        var service = new WithdrawalServiceImpl(repository, whitelist, events, custody);
        var entry = service.addWhitelist(new AddWhitelistRequest(owner, "ETH", "ETHEREUM", "0x" + "1".repeat(40), "wallet"));
        assertTrue(entry.isActive());

        // When
        var response = new WithdrawalController(service).deleteWhitelist(entry.id());

        // Then
        assertEquals(HttpStatus.NO_CONTENT, response.getStatusCode());
        assertFalse(service.getUserWhitelists(owner).getFirst().isActive());
    }

    @Test
    @DisplayName("Given an inactive entry and a large withdrawal, When rejected without a reason, Then the decision has a default explanation")
    void preservesReasonForManualRejection() {
        // Given
        var service = new WithdrawalServiceImpl(repository, whitelist, events, custody);
        var entry = service.addWhitelist(new AddWhitelistRequest(owner, "ETH", "ETHEREUM", "0x" + "1".repeat(40), "old"));
        service.deleteWhitelist(entry.id());
        var pending = service.requestWithdrawal(new RequestWithdrawalDto(owner, "ETH", "ETHEREUM",
                "0x" + "2".repeat(40), new BigDecimal("100"), "123456"));
        assertEquals(WithdrawalStatus.PENDING_ADMIN_APPROVAL, pending.status());

        // When
        var result = service.adminReview(pending.id(), new AdminReviewWithdrawalRequest("reviewer", "REJECT", null));

        // Then
        assertEquals(WithdrawalStatus.REJECTED, result.status());
        assertEquals("Rejected by compliance officer", result.rejectionReason());
        assertNull(result.txHash());
    }

    @Test
    @DisplayName("Given dry-run custody, When the network is missing or unknown, Then no default EVM transaction is simulated")
    void rejectsUnrecognizedNetworks() {
        // Given
        assertFalse(custody.isLiveBroadcastEnabled());

        // When
        var missing = assertThrows(UnsupportedOperationException.class,
                () -> custody.executeWithdrawal(null, ADDRESS, BigDecimal.ONE));
        var unknown = assertThrows(UnsupportedOperationException.class,
                () -> custody.executeWithdrawal("UNKNOWN", ADDRESS, BigDecimal.ONE));

        // Then
        assertEquals(missing.getMessage(), unknown.getMessage());
    }

    @Test
    @DisplayName("Given Solana dry-run custody, When an address is derived, Then the result remains local")
    void keepsSolanaLocal() {
        // Given
        assertFalse(custody.isLiveBroadcastEnabled());

        // When
        var result = custody.executeWithdrawal("SOLANA", ADDRESS, BigDecimal.ONE);

        // Then
        assertFalse(result.liveBroadcast());
        assertFalse(result.fromAddress().isBlank());
        assertTrue(result.signedRawTxHex().isEmpty());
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
