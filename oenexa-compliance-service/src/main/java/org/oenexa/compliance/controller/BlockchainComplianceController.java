package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.service.BlockchainComplianceService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/compliance/blockchain")
@RequiredArgsConstructor
public class BlockchainComplianceController {

    private final BlockchainComplianceService blockchainComplianceService;

    @PostMapping("/screen")
    public ResponseEntity<ApiResponse<BlockchainScreeningResponse>> screenWallet(
            @Valid @RequestBody BlockchainScreeningRequest request) {
        BlockchainScreeningResponse response = blockchainComplianceService.screenWallet(request);
        return ResponseEntity.ok(ApiResponse.success("Blockchain wallet screening completed", response));
    }
}
