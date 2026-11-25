package org.oenexa.admin.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.admin.dto.AdminKycDecisionResponse;
import org.oenexa.admin.dto.AdminKycReviewRequest;
import org.oenexa.admin.service.AdminKycService;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/kyc")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminKycController {

    private final AdminKycService adminKycService;

    @PostMapping("/reviews")
    public ResponseEntity<ApiResponse<AdminKycDecisionResponse>> submitDecision(
            @Valid @RequestBody AdminKycReviewRequest request
    ) {
        AdminKycDecisionResponse decision = adminKycService.submitReviewDecision(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Admin KYC decision recorded", decision));
    }

    @GetMapping("/{customerId}/history")
    public ResponseEntity<ApiResponse<List<AdminKycDecisionResponse>>> getHistory(
            @PathVariable("customerId") String customerId
    ) {
        return ResponseEntity.ok(ApiResponse.success(
                "KYC review history retrieved", adminKycService.getReviewHistory(customerId)));
    }
}
