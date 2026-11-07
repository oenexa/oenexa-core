package org.oenexa.wallet.controller;

import jakarta.validation.Valid;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.wallet.dto.*;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.service.UserWalletProvisioningService;
import org.oenexa.wallet.service.WalletService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {

    private final WalletService walletService;
    private final UserWalletProvisioningService userWalletProvisioningService;

    public WalletController(WalletService walletService) {
        this(walletService, null);
    }

    @Autowired
    public WalletController(WalletService walletService,
                            @Autowired(required = false) UserWalletProvisioningService userWalletProvisioningService) {
        this.walletService = walletService;
        this.userWalletProvisioningService = userWalletProvisioningService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<WalletResponse>> createWallet(@Valid @RequestBody CreateWalletRequest request) {
        WalletResponse response = walletService.createWallet(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Wallet created successfully", response));
    }

    @GetMapping("/id/{id}")
    public ResponseEntity<ApiResponse<WalletResponse>> getWalletById(@PathVariable Long id) {
        WalletResponse response = walletService.getWalletById(id);
        return ResponseEntity.ok(ApiResponse.success("Wallet retrieved successfully", response));
    }

    @GetMapping("/uuid/{uuid}")
    public ResponseEntity<ApiResponse<WalletResponse>> getWalletByUuid(@PathVariable String uuid) {
        WalletResponse response = walletService.getWalletByUuid(uuid);
        return ResponseEntity.ok(ApiResponse.success("Wallet retrieved successfully", response));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<ApiResponse<List<WalletResponse>>> getUserWallets(
            @PathVariable Long userId,
            @RequestParam(required = false) WalletEntity.WalletType type) {
        List<WalletResponse> responses = walletService.getUserWallets(userId, type);
        return ResponseEntity.ok(ApiResponse.success("User wallets retrieved successfully", responses));
    }

    @GetMapping("/id/{id}/balance")
    public ResponseEntity<ApiResponse<WalletBalanceResponse>> getWalletBalance(@PathVariable Long id) {
        WalletBalanceResponse response = walletService.getWalletBalance(id);
        return ResponseEntity.ok(ApiResponse.success("Wallet balance retrieved successfully", response));
    }

    @PatchMapping("/id/{id}/status")
    public ResponseEntity<ApiResponse<WalletResponse>> updateWalletStatus(
            @PathVariable Long id,
            @Valid @RequestBody UpdateWalletStatusRequest request) {
        WalletResponse response = walletService.updateWalletStatus(id, request.getStatus());
        return ResponseEntity.ok(ApiResponse.success("Wallet status updated successfully", response));
    }

    @PostMapping("/id/{id}/lock")
    public ResponseEntity<ApiResponse<WalletBalanceResponse>> lockBalance(
            @PathVariable Long id,
            @Valid @RequestBody LockBalanceRequest request) {
        WalletBalanceResponse response = walletService.lockBalance(id, request.getAmount(), request.getReason());
        return ResponseEntity.ok(ApiResponse.success("Balance locked successfully", response));
    }

    @PostMapping("/id/{id}/unlock")
    public ResponseEntity<ApiResponse<WalletBalanceResponse>> unlockBalance(
            @PathVariable Long id,
            @Valid @RequestBody UnlockBalanceRequest request) {
        WalletBalanceResponse response = walletService.unlockBalance(id, request.getAmount(), request.getReason());
        return ResponseEntity.ok(ApiResponse.success("Balance unlocked successfully", response));
    }

    @PostMapping("/transfer")
    public ResponseEntity<ApiResponse<WalletTransferResponse>> transfer(
            @Valid @RequestBody WalletTransferRequest request) {
        WalletTransferResponse response = walletService.transfer(request);
        return ResponseEntity.ok(ApiResponse.success("Transfer completed successfully", response));
    }

    @GetMapping("/id/{id}/transactions")
    public ResponseEntity<ApiResponse<List<WalletTransactionResponse>>> getWalletTransactions(
            @PathVariable Long id) {
        List<WalletTransactionResponse> responses = walletService.getWalletTransactions(id);
        return ResponseEntity.ok(ApiResponse.success("Wallet transactions retrieved successfully", responses));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<List<WalletEntity>> getWallets(@PathVariable Long userId) {
        return ResponseEntity.ok(walletService.getWallets(userId));
    }

    // =========================================================================
    // MULTI-COIN DEPOSIT & ADDRESS PROVISIONING ENDPOINTS (PHASE 4)
    // =========================================================================

    @PostMapping("/provision/{userId}")
    public ResponseEntity<ApiResponse<UserWalletProvisionResponse>> provisionUserWallets(
            @PathVariable Long userId) {
        if (userWalletProvisioningService == null) {
            throw new IllegalStateException("UserWalletProvisioningService is not configured");
        }
        UserWalletProvisionResponse response = userWalletProvisioningService.provisionUserWallets(userId);
        return ResponseEntity.ok(ApiResponse.success("Multi-coin user wallets provisioned successfully", response));
    }

    @GetMapping("/user/{userId}/addresses")
    public ResponseEntity<ApiResponse<List<UserWalletSummaryDto>>> getUserAddresses(
            @PathVariable Long userId) {
        if (userWalletProvisioningService == null) {
            throw new IllegalStateException("UserWalletProvisioningService is not configured");
        }
        List<UserWalletSummaryDto> list = userWalletProvisioningService.getUserAddresses(userId);
        return ResponseEntity.ok(ApiResponse.success("User deposit addresses retrieved successfully", list));
    }

    @PostMapping("/addresses/generate")
    public ResponseEntity<ApiResponse<WalletAddressResponse>> generateDepositAddress(
            @Valid @RequestBody GenerateDepositAddressRequest request) {
        WalletAddressResponse response = walletService.generateDepositAddress(request);
        return ResponseEntity.ok(ApiResponse.success("Deposit address generated successfully", response));
    }

    @GetMapping("/addresses/{userId}")
    public ResponseEntity<ApiResponse<List<WalletAddressResponse>>> getDepositAddresses(
            @PathVariable Long userId,
            @RequestParam(required = false) String currency) {
        List<WalletAddressResponse> responses = walletService.getDepositAddresses(userId, currency);
        return ResponseEntity.ok(ApiResponse.success("Deposit addresses retrieved successfully", responses));
    }

    @PostMapping("/deposit")
    public ResponseEntity<ApiResponse<DepositFundsResponse>> depositFunds(
            @Valid @RequestBody DepositFundsRequest request) {
        DepositFundsResponse response = walletService.depositFunds(request);
        return ResponseEntity.ok(ApiResponse.success("Funds deposited and credited successfully", response));
    }

    @GetMapping("/user/{userId}/portfolio")
    public ResponseEntity<ApiResponse<PortfolioSummaryResponse>> getPortfolioSummary(
            @PathVariable Long userId) {
        PortfolioSummaryResponse response = walletService.getPortfolioSummary(userId);
        return ResponseEntity.ok(ApiResponse.success("Portfolio summary retrieved successfully", response));
    }

    // =========================================================================
    // MULTI-COIN WITHDRAWAL & NETWORK FEE ENDPOINTS
    // =========================================================================

    @PostMapping("/withdraw")
    public ResponseEntity<ApiResponse<WithdrawFundsResponse>> withdrawFunds(
            @Valid @RequestBody WithdrawFundsRequest request) {
        WithdrawFundsResponse response = walletService.withdrawFunds(request);
        return ResponseEntity.ok(ApiResponse.success("Funds withdrawn and transaction broadcasted successfully", response));
    }

    @GetMapping("/withdraw/fees")
    public ResponseEntity<ApiResponse<List<NetworkFeeDto>>> getWithdrawalFees(
            @RequestParam(required = false) String currency) {
        List<NetworkFeeDto> fees = walletService.getWithdrawalFees(currency);
        return ResponseEntity.ok(ApiResponse.success("Withdrawal fee schedule retrieved successfully", fees));
    }
}
