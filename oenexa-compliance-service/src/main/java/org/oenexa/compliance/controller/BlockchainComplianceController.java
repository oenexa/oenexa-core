package org.oenexa.compliance.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.compliance.dto.BlockchainScreeningRequest;
import org.oenexa.compliance.dto.BlockchainScreeningResponse;
import org.oenexa.compliance.dto.CounterpartyVaspDto;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationRequest;
import org.oenexa.compliance.dto.OnChainTransactionEvaluationResponse;
import org.oenexa.compliance.dto.TravelRuleInitiateRequest;
import org.oenexa.compliance.dto.TravelRuleTransferDto;
import org.oenexa.compliance.dto.TravelRuleVerificationRequest;
import org.oenexa.compliance.service.BlockchainComplianceService;
import org.oenexa.compliance.service.TravelRuleService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/compliance/blockchain")
@RequiredArgsConstructor
public class BlockchainComplianceController {

    private final BlockchainComplianceService blockchainComplianceService;
    private final TravelRuleService travelRuleService;

    @PostMapping("/screen")
    public ResponseEntity<ApiResponse<BlockchainScreeningResponse>> screenWallet(
            @Valid @RequestBody BlockchainScreeningRequest request) {
        BlockchainScreeningResponse response = blockchainComplianceService.screenWallet(request);
        return ResponseEntity.ok(ApiResponse.success("Blockchain wallet screening completed", response));
    }

    @PostMapping("/screen-wallet")
    public ResponseEntity<ApiResponse<BlockchainScreeningResponse>> screenWalletDetailed(
            @Valid @RequestBody BlockchainScreeningRequest request) {
        BlockchainScreeningResponse response = blockchainComplianceService.screenWallet(request);
        return ResponseEntity.ok(ApiResponse.success("Blockchain wallet screening completed", response));
    }

    @PostMapping("/evaluate-transaction")
    public ResponseEntity<ApiResponse<OnChainTransactionEvaluationResponse>> evaluateTransaction(
            @Valid @RequestBody OnChainTransactionEvaluationRequest request) {
        OnChainTransactionEvaluationResponse response = blockchainComplianceService.evaluateTransaction(request);
        return ResponseEntity.ok(ApiResponse.success("On-chain transaction evaluated successfully", response));
    }

    @GetMapping("/wallet/{walletAddress}")
    public ResponseEntity<ApiResponse<BlockchainScreeningResponse>> getWalletScreening(
            @PathVariable String walletAddress) {
        BlockchainScreeningResponse response = blockchainComplianceService.getScreeningByWallet(walletAddress);
        return ResponseEntity.ok(ApiResponse.success("Wallet screening retrieved", response));
    }

    @PostMapping("/travel-rule/initiate")
    public ResponseEntity<ApiResponse<TravelRuleTransferDto>> initiateTravelRule(
            @Valid @RequestBody TravelRuleInitiateRequest request) {
        TravelRuleTransferDto dto = travelRuleService.initiateTravelRule(request);
        return ResponseEntity.ok(ApiResponse.success("Travel rule transfer initiated", dto));
    }

    @PostMapping("/travel-rule/verify")
    public ResponseEntity<ApiResponse<TravelRuleTransferDto>> verifyTravelRule(
            @Valid @RequestBody TravelRuleVerificationRequest request) {
        TravelRuleTransferDto dto = travelRuleService.verifyTravelRule(request);
        return ResponseEntity.ok(ApiResponse.success("Travel rule verification completed", dto));
    }

    @GetMapping("/travel-rule/{transferId}")
    public ResponseEntity<ApiResponse<TravelRuleTransferDto>> getTravelRuleTransfer(
            @PathVariable String transferId) {
        TravelRuleTransferDto dto = travelRuleService.getTransfer(transferId);
        return ResponseEntity.ok(ApiResponse.success("Travel rule transfer retrieved", dto));
    }

    @GetMapping("/vasp/{vaspId}")
    public ResponseEntity<ApiResponse<CounterpartyVaspDto>> getVasp(
            @PathVariable String vaspId) {
        CounterpartyVaspDto dto = travelRuleService.getVasp(vaspId);
        return ResponseEntity.ok(ApiResponse.success("VASP details retrieved", dto));
    }

    @GetMapping("/vasps")
    public ResponseEntity<ApiResponse<List<CounterpartyVaspDto>>> listVasps() {
        List<CounterpartyVaspDto> vasps = travelRuleService.listVasps();
        return ResponseEntity.ok(ApiResponse.success("VASP directory retrieved", vasps));
    }
}
