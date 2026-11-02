package org.oenexa.wallet.controller;

import jakarta.validation.Valid;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.wallet.dto.CreateWalletRequest;
import org.oenexa.wallet.dto.UpdateWalletStatusRequest;
import org.oenexa.wallet.dto.WalletBalanceResponse;
import org.oenexa.wallet.dto.WalletResponse;
import org.oenexa.wallet.entity.WalletEntity;
import org.oenexa.wallet.service.WalletService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/wallets")
public class WalletController {

    private final WalletService walletService;

    public WalletController(WalletService walletService) {
        this.walletService = walletService;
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

    @GetMapping("/{userId}")
    public ResponseEntity<List<WalletEntity>> getWallets(@PathVariable Long userId) {
        return ResponseEntity.ok(walletService.getWallets(userId));
    }
}
