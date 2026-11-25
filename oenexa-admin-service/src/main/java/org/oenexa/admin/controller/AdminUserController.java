package org.oenexa.admin.controller;

import lombok.RequiredArgsConstructor;
import org.oenexa.admin.dto.AdminUserResponse;
import org.oenexa.admin.service.AdminUserService;
import org.oenexa.common.constant.AccountStatus;
import org.oenexa.common.constant.AccountTier;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminUserController {

    private final AdminUserService adminUserService;

    @PostMapping("/{userId}/sync")
    public ResponseEntity<ApiResponse<AdminUserResponse>> syncUser(
            @PathVariable("userId") String userId,
            @RequestParam("email") String email,
            @RequestParam(value = "tier", required = false) AccountTier tier
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Admin user directory synced", adminUserService.registerOrSyncUser(userId, email, tier)));
    }

    @PatchMapping("/{userId}/status")
    public ResponseEntity<ApiResponse<AdminUserResponse>> updateStatus(
            @PathVariable("userId") String userId,
            @RequestParam("status") AccountStatus status,
            @RequestParam(value = "reason", required = false) String reason,
            @RequestParam("operatorId") String operatorId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Account status updated", adminUserService.updateAccountStatus(userId, status, reason, operatorId)));
    }

    @PatchMapping("/{userId}/tier")
    public ResponseEntity<ApiResponse<AdminUserResponse>> updateTier(
            @PathVariable("userId") String userId,
            @RequestParam("tier") AccountTier tier,
            @RequestParam("operatorId") String operatorId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "Account tier updated", adminUserService.updateAccountTier(userId, tier, operatorId)));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<AdminUserResponse>> getUser(@PathVariable("userId") String userId) {
        return ResponseEntity.ok(ApiResponse.success("User retrieved", adminUserService.getUser(userId)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<AdminUserResponse>>> listUsers() {
        return ResponseEntity.ok(ApiResponse.success("Users listed", adminUserService.listUsers()));
    }
}
