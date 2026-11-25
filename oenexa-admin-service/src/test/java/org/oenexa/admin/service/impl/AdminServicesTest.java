package org.oenexa.admin.service.impl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.admin.dto.AdminKycReviewRequest;
import org.oenexa.admin.dto.AdminTransactionResponse;
import org.oenexa.admin.dto.AdminUserResponse;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.common.constant.AccountTier;
import org.oenexa.common.constant.KycStatus;
import org.oenexa.common.exception.ResourceNotFoundException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Admin Services Validation & Edge-Case BDD Test Suite")
class AdminServicesTest {

    @Test
    @DisplayName("Given KYC service validation cases, When null or blank args supplied, Then throw IllegalArgumentException")
    void testAdminKycServiceValidation() {
        // Given
        AdminKycServiceImpl svc = new AdminKycServiceImpl();

        // When & Then
        assertTrue(svc.getReviewHistory("unknown").isEmpty());
        assertThrows(IllegalArgumentException.class, () -> svc.getReviewHistory(null));
        assertThrows(IllegalArgumentException.class, () -> svc.getReviewHistory("   "));
        assertThrows(IllegalArgumentException.class, () -> svc.submitReviewDecision(null));
        assertThrows(IllegalArgumentException.class, () -> svc.submitReviewDecision(
                new AdminKycReviewRequest(null, KycStatus.TIER1, "a", "r")));
        assertThrows(IllegalArgumentException.class, () -> svc.submitReviewDecision(
                new AdminKycReviewRequest(" ", KycStatus.TIER1, "a", "r")));
        assertThrows(IllegalArgumentException.class, () -> svc.submitReviewDecision(
                new AdminKycReviewRequest("c", KycStatus.TIER1, null, "r")));
        assertThrows(IllegalArgumentException.class, () -> svc.submitReviewDecision(
                new AdminKycReviewRequest("c", KycStatus.TIER1, " ", "r")));
        assertThrows(IllegalArgumentException.class, () -> svc.submitReviewDecision(
                new AdminKycReviewRequest("c", KycStatus.TIER1, "a", null)));
        assertThrows(IllegalArgumentException.class, () -> svc.submitReviewDecision(
                new AdminKycReviewRequest("c", KycStatus.TIER1, "a", " ")));
        assertThrows(IllegalArgumentException.class, () -> svc.submitReviewDecision(
                new AdminKycReviewRequest("c", null, "a", "r")));
    }

    @Test
    @DisplayName("Given user service validation and default branches, When invoked, Then enforce invariants and 404 lookups")
    void testAdminUserServiceValidation() {
        // Given
        AdminUserServiceImpl svc = new AdminUserServiceImpl();
        AdminUserResponse defaultTier = svc.registerOrSyncUser("u-1", "u1@oenexa.com", null);

        // When & Then
        assertEquals(AccountTier.BASIC, defaultTier.tier());
        AdminUserResponse defaultReason = svc.updateAccountStatus("u-1", AccountStatus.ACTIVE, "   ", "ops-1");
        assertEquals("ADMIN_ACTION", defaultReason.statusReason());
        AdminUserResponse nullReason = svc.updateAccountStatus("u-1", AccountStatus.LOCKED, null, "ops-1");
        assertEquals("ADMIN_ACTION", nullReason.statusReason());

        assertThrows(ResourceNotFoundException.class, () -> svc.getUser("missing"));
        assertThrows(IllegalArgumentException.class, () -> svc.getUser(null));
        assertThrows(IllegalArgumentException.class, () -> svc.getUser("  "));
        assertThrows(IllegalArgumentException.class, () -> svc.registerOrSyncUser(null, "e@x.com", null));
        assertThrows(IllegalArgumentException.class, () -> svc.registerOrSyncUser(" ", "e@x.com", null));
        assertThrows(IllegalArgumentException.class, () -> svc.registerOrSyncUser("u-2", null, null));
        assertThrows(IllegalArgumentException.class, () -> svc.registerOrSyncUser("u-2", " ", null));
        assertThrows(IllegalArgumentException.class, () -> svc.updateAccountStatus("u-1", null, "r", "ops"));
        assertThrows(IllegalArgumentException.class, () -> svc.updateAccountStatus("u-1", AccountStatus.ACTIVE, "r", null));
        assertThrows(IllegalArgumentException.class, () -> svc.updateAccountStatus("u-1", AccountStatus.ACTIVE, "r", " "));
        assertThrows(IllegalArgumentException.class, () -> svc.updateAccountTier("u-1", null, "ops"));
        assertThrows(IllegalArgumentException.class, () -> svc.updateAccountTier("u-1", AccountTier.VIP, null));
        assertThrows(IllegalArgumentException.class, () -> svc.updateAccountTier("u-1", AccountTier.VIP, " "));
    }

    @Test
    @DisplayName("Given transaction review service states and system service guards, When tested, Then enforce valid actions and operators")
    void testTransactionAndSystemValidation() {
        // Given
        AdminTransactionServiceImpl txSvc = new AdminTransactionServiceImpl();
        AdminSystemServiceImpl sysSvc = new AdminSystemServiceImpl();

        // When
        txSvc.reviewTransaction("tx-freez", new AdminTransactionResponse.ReviewRequest("u1", "ETH", null, "FREEZE", "rev", null));
        txSvc.reviewTransaction("tx-appr", new AdminTransactionResponse.ReviewRequest("u1", "ETH", BigDecimal.ONE, "APPROVE", "rev", "ok"));

        // Then
        assertEquals(1, txSvc.listFlaggedTransactions().size());
        assertThrows(ResourceNotFoundException.class, () -> txSvc.getTransactionReview("tx-missing"));
        assertThrows(IllegalArgumentException.class, () -> txSvc.getTransactionReview(null));
        assertThrows(IllegalArgumentException.class, () -> txSvc.getTransactionReview(" "));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction(null, null));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction(" ", null));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1", null));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1",
                new AdminTransactionResponse.ReviewRequest(null, "BTC", BigDecimal.ONE, "HOLD", "r", null)));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1",
                new AdminTransactionResponse.ReviewRequest(" ", "BTC", BigDecimal.ONE, "HOLD", "r", null)));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1",
                new AdminTransactionResponse.ReviewRequest("u", null, BigDecimal.ONE, "HOLD", "r", null)));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1",
                new AdminTransactionResponse.ReviewRequest("u", " ", BigDecimal.ONE, "HOLD", "r", null)));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1",
                new AdminTransactionResponse.ReviewRequest("u", "BTC", BigDecimal.ONE, null, "r", null)));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1",
                new AdminTransactionResponse.ReviewRequest("u", "BTC", BigDecimal.ONE, " ", "r", null)));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1",
                new AdminTransactionResponse.ReviewRequest("u", "BTC", BigDecimal.ONE, "HOLD", null, null)));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1",
                new AdminTransactionResponse.ReviewRequest("u", "BTC", BigDecimal.ONE, "HOLD", " ", null)));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1",
                new AdminTransactionResponse.ReviewRequest("u", "BTC", BigDecimal.ZERO, "HOLD", "r", null)));
        assertThrows(IllegalArgumentException.class, () -> txSvc.reviewTransaction("tx-1",
                new AdminTransactionResponse.ReviewRequest("u", "BTC", BigDecimal.ONE, "INVALID_ACT", "r", null)));

        var blankReason = sysSvc.updateOperationalControls(false, false, false, "   ", "ops");
        assertEquals("OPERATOR_OVERRIDE", blankReason.reason());
        var nullReason = sysSvc.updateOperationalControls(false, false, false, null, "ops");
        assertEquals("OPERATOR_OVERRIDE", nullReason.reason());
        assertThrows(IllegalArgumentException.class, () -> sysSvc.updateOperationalControls(false, false, false, "r", null));
        assertThrows(IllegalArgumentException.class, () -> sysSvc.updateOperationalControls(false, false, false, "r", " "));
    }
}
