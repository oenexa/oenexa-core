package org.oenexa.withdrawal.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.withdrawal.dto.*;
import org.oenexa.withdrawal.entity.WithdrawalStatus;
import org.oenexa.withdrawal.kafka.FakeWithdrawalEventPublisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class WithdrawalServiceTest {

    @Autowired
    private WithdrawalService withdrawalService;

    @Autowired
    private FakeWithdrawalEventPublisher eventPublisher;

    @BeforeEach
    void setUp() {
        eventPublisher.clear();
    }

    @Test
    @DisplayName("Should auto-approve, sign, and broadcast small amount withdrawal")
    void shouldAutoApproveSmallWithdrawal() {
        String userId = "user-small-" + UUID.randomUUID();

        // 500 USDT (<= $10,000 threshold)
        RequestWithdrawalDto request = new RequestWithdrawalDto(
            userId,
            "USDT",
            "TRC20",
            "TXabc1234567890abcdef1234567890abc",
            new BigDecimal("500.00"),
            "123456"
        );

        WithdrawalResponseDto response = withdrawalService.requestWithdrawal(request);

        assertNotNull(response);
        assertEquals(WithdrawalStatus.COMPLETED, response.status());
        assertFalse(response.requiresAdminApproval());
        assertEquals("SYSTEM_AUTO_APPROVER", response.adminApprovedBy());
        assertEquals(new BigDecimal("500.00000000"), response.amount());
        assertEquals(new BigDecimal("1.00000000"), response.fee());
        assertEquals(new BigDecimal("499.00000000"), response.netAmount());
        assertNotNull(response.txHash());
        assertTrue(response.txHash().startsWith("0x"));

        // Verify published lifecycle events
        List<String> events = eventPublisher.getPublishedEvents();
        assertTrue(events.stream().anyMatch(e -> e.startsWith("withdrawal.requested:" + response.id())));
        assertTrue(events.stream().anyMatch(e -> e.startsWith("withdrawal.approved:" + response.id())));
        assertTrue(events.stream().anyMatch(e -> e.startsWith("withdrawal.broadcasted:" + response.id())));
        assertTrue(events.stream().anyMatch(e -> e.startsWith("withdrawal.confirmed:" + response.id())));
    }

    @Test
    @DisplayName("Should route large amount withdrawal to admin approval and complete after admin approval")
    void shouldRouteLargeWithdrawalToAdminApproval() {
        String userId = "user-large-" + UUID.randomUUID();

        // 1 BTC (~ $68,500 > $10,000 threshold)
        RequestWithdrawalDto request = new RequestWithdrawalDto(
            userId,
            "BTC",
            "BITCOIN",
            "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh",
            new BigDecimal("1.00000000"),
            "654321"
        );

        WithdrawalResponseDto response = withdrawalService.requestWithdrawal(request);

        assertNotNull(response);
        assertEquals(WithdrawalStatus.PENDING_ADMIN_APPROVAL, response.status());
        assertTrue(response.requiresAdminApproval());
        assertNull(response.txHash());

        // Check pending approvals
        List<WithdrawalResponseDto> pendingList = withdrawalService.getPendingApprovals();
        assertTrue(pendingList.stream().anyMatch(w -> w.id().equals(response.id())));

        // Admin approves
        AdminReviewWithdrawalRequest reviewReq = new AdminReviewWithdrawalRequest(
            "admin-compliance-01",
            "APPROVE",
            "Verified KYC Tier 3 institutional limits"
        );

        WithdrawalResponseDto approved = withdrawalService.adminReview(response.id(), reviewReq);
        assertEquals(WithdrawalStatus.COMPLETED, approved.status());
        assertEquals("admin-compliance-01", approved.adminApprovedBy());
        assertNotNull(approved.txHash());
    }

    @Test
    @DisplayName("Should reject and block withdrawal to sanctioned address")
    void shouldBlockSanctionedAddress() {
        String userId = "user-sanction-" + UUID.randomUUID();

        RequestWithdrawalDto request = new RequestWithdrawalDto(
            userId,
            "ETH",
            "ETHEREUM",
            "0x-sanctioned-ofac-flagged-address-001",
            new BigDecimal("2.0"),
            "112233"
        );

        WithdrawalResponseDto response = withdrawalService.requestWithdrawal(request);

        assertEquals(WithdrawalStatus.BLOCKED, response.status());
        assertEquals(100, response.riskScore());
        assertTrue(response.rejectionReason().contains("Sanctioned"));
    }

    @Test
    @DisplayName("Should enforce whitelist policy when whitelist addresses exist for asset")
    void shouldEnforceWhitelistPolicy() {
        String userId = "user-wl-" + UUID.randomUUID();
        String allowedAddr = "0xAllowedAddress1111111111111111111111";

        // Add whitelist address
        withdrawalService.addWhitelist(new AddWhitelistRequest(
            userId, "ETH", "ETHEREUM", allowedAddr, "My Ledger Cold Wallet"
        ));

        // Attempt withdrawal to non-whitelisted address
        RequestWithdrawalDto invalidReq = new RequestWithdrawalDto(
            userId,
            "ETH",
            "ETHEREUM",
            "0xNotWhitelistedAddress2222222222222",
            new BigDecimal("0.5"),
            "123456"
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> 
            withdrawalService.requestWithdrawal(invalidReq)
        );
        assertTrue(ex.getMessage().contains("whitelist"));

        // Attempt withdrawal to allowed address
        RequestWithdrawalDto validReq = new RequestWithdrawalDto(
            userId,
            "ETH",
            "ETHEREUM",
            allowedAddr,
            new BigDecimal("0.5"),
            "123456"
        );

        WithdrawalResponseDto okRes = withdrawalService.requestWithdrawal(validReq);
        assertEquals(WithdrawalStatus.COMPLETED, okRes.status());
    }

    @Test
    @DisplayName("Should reject withdrawal with invalid 2FA code")
    void shouldRejectInvalid2Fa() {
        RequestWithdrawalDto request = new RequestWithdrawalDto(
            "user-1",
            "BTC",
            "BITCOIN",
            "1A1zP1eP5QGefi2DMPTfTL5SLmv7DivfNa",
            new BigDecimal("0.01"),
            "12" // too short
        );

        assertThrows(IllegalArgumentException.class, () -> 
            withdrawalService.requestWithdrawal(request)
        );
    }
}
