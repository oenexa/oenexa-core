package org.oenexa.banking.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.banking.dto.request.AddBeneficiaryRequest;
import org.oenexa.banking.dto.request.ConfirmBankDepositRequest;
import org.oenexa.banking.dto.request.InitiateBankWithdrawalRequest;
import org.oenexa.banking.dto.request.InitiateTransferRequest;
import org.oenexa.banking.dto.response.*;
import org.oenexa.banking.entity.BankingRail;
import org.oenexa.banking.service.BankingService;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/banking")
@RequiredArgsConstructor
public class BankingController {

    private final BankingService bankingService;

    @PostMapping("/transfers")
    public ResponseEntity<ApiResponse<TransferResponse>> transfer(
            @Valid @RequestBody InitiateTransferRequest request
    ) {
        TransferResponse response = bankingService.initiateTransfer(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Transfer initiated successfully", response));
    }

    @GetMapping("/iban/validate")
    public ResponseEntity<ApiResponse<IbanValidationResponse>> validateIban(
            @RequestParam String iban
    ) {
        IbanValidationResponse response = bankingService.validateIbanStructured(iban);
        return ResponseEntity.ok(ApiResponse.success("IBAN validation evaluated", response));
    }

    @GetMapping("/deposit-instructions")
    public ResponseEntity<ApiResponse<BankDepositInstructionsDto>> getDepositInstructions(
            @RequestParam(required = false) Long userId,
            @RequestParam(defaultValue = "EUR") String currency,
            @RequestParam(required = false) BankingRail rail
    ) {
        BankDepositInstructionsDto instructions = bankingService.getDepositInstructions(userId, currency, rail);
        return ResponseEntity.ok(ApiResponse.success("Bank deposit instructions retrieved successfully", instructions));
    }

    @PostMapping("/deposits/confirm")
    public ResponseEntity<ApiResponse<BankDepositReceiptDto>> confirmDeposit(
            @Valid @RequestBody ConfirmBankDepositRequest request
    ) {
        BankDepositReceiptDto receipt = bankingService.confirmBankDeposit(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Bank deposit confirmed and credited", receipt));
    }

    @PostMapping("/withdrawals")
    public ResponseEntity<ApiResponse<BankWithdrawalReceiptDto>> initiateWithdrawal(
            @Valid @RequestBody InitiateBankWithdrawalRequest request
    ) {
        BankWithdrawalReceiptDto receipt = bankingService.initiateBankWithdrawal(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Bank wire withdrawal submitted for execution", receipt));
    }

    @PostMapping("/beneficiaries")
    public ResponseEntity<ApiResponse<BeneficiaryResponse>> addBeneficiary(
            @Valid @RequestBody AddBeneficiaryRequest request
    ) {
        BeneficiaryResponse res = bankingService.addBeneficiary(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Beneficiary bank account added", res));
    }

    @GetMapping("/beneficiaries")
    public ResponseEntity<ApiResponse<List<BeneficiaryResponse>>> getBeneficiaries(
            @RequestParam Long userId
    ) {
        List<BeneficiaryResponse> list = bankingService.getBeneficiaries(userId);
        return ResponseEntity.ok(ApiResponse.success("Beneficiaries retrieved", list));
    }
}
