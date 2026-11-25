package org.oenexa.admin.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.admin.dto.*;
import org.oenexa.admin.service.impl.*;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.common.constant.AccountTier;
import org.oenexa.common.constant.KycStatus;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Admin Controllers BDD Test Suite")
class AdminControllersTest {

    private AdminKycController kycController;
    private AdminUserController userController;
    private AdminTransactionController transactionController;
    private AdminSystemController systemController;

    @BeforeEach
    void setUp() {
        kycController = new AdminKycController(new AdminKycServiceImpl());
        userController = new AdminUserController(new AdminUserServiceImpl());
        transactionController = new AdminTransactionController(new AdminTransactionServiceImpl());
        systemController = new AdminSystemController(new AdminSystemServiceImpl());
    }

    @Test
    @DisplayName("Given KYC decision request, When submitted and queried via AdminKycController, Then return 201 and review history")
    void testAdminKycController() {
        // Given
        AdminKycReviewRequest req = new AdminKycReviewRequest("cust-1", KycStatus.TIER2, "admin-1", "Verified passport");

        // When
        ResponseEntity<ApiResponse<AdminKycDecisionResponse>> created = kycController.submitDecision(req);
        ResponseEntity<ApiResponse<List<AdminKycDecisionResponse>>> history = kycController.getHistory("cust-1");

        // Then
        assertEquals(HttpStatus.CREATED, created.getStatusCode());
        assertEquals(KycStatus.TIER2, created.getBody().getData().status());
        assertEquals(1, history.getBody().getData().size());
    }

    @Test
    @DisplayName("Given user lifecycle requests, When invoked via AdminUserController, Then manage sync, status, tier, and reads")
    void testAdminUserController() {
        // Given & When
        var synced = userController.syncUser("usr-1", "u1@oenexa.com", AccountTier.STANDARD);
        var suspended = userController.updateStatus("usr-1", AccountStatus.SUSPENDED, "AML review", "admin-2");
        var upgraded = userController.updateTier("usr-1", AccountTier.VIP, "admin-2");
        var fetched = userController.getUser("usr-1");
        var all = userController.listUsers();

        // Then
        assertEquals(AccountTier.STANDARD, synced.getBody().getData().tier());
        assertEquals(AccountStatus.SUSPENDED, suspended.getBody().getData().status());
        assertEquals(AccountTier.VIP, upgraded.getBody().getData().tier());
        assertEquals("usr-1", fetched.getBody().getData().userId());
        assertEquals(1, all.getBody().getData().size());
    }

    @Test
    @DisplayName("Given transaction review requests, When submitted and fetched via AdminTransactionController, Then track holds and approvals")
    void testAdminTransactionController() {
        // Given
        AdminTransactionResponse.ReviewRequest holdReq = new AdminTransactionResponse.ReviewRequest(
                "usr-1", "BTC", new BigDecimal("2.50"), "HOLD", "admin-1", "Source of funds check");

        // When
        var reviewed = transactionController.reviewTransaction("tx-100", holdReq);
        var fetched = transactionController.getTransactionReview("tx-100");
        var flagged = transactionController.listFlagged();

        // Then
        assertEquals("HOLD", reviewed.getBody().getData().state());
        assertEquals("tx-100", fetched.getBody().getData().transactionId());
        assertEquals(1, flagged.getBody().getData().size());
    }

    @Test
    @DisplayName("Given system operational controls, When queried and toggled via AdminSystemController, Then reflect kill-switch states")
    void testAdminSystemController() {
        // When
        var initial = systemController.getStatus();
        var updated = systemController.updateControls(true, true, true, "Emergency maintenance", "admin-ops");

        // Then
        assertFalse(initial.getBody().getData().maintenanceMode());
        assertTrue(updated.getBody().getData().maintenanceMode());
        assertTrue(updated.getBody().getData().tradingHalted());
        assertTrue(updated.getBody().getData().withdrawalsHalted());
        assertEquals("Emergency maintenance", updated.getBody().getData().reason());
    }
}
