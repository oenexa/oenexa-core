package org.oenexa.banking.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.oenexa.banking.dto.request.InitiateTransferRequest;
import org.oenexa.banking.dto.response.IbanValidationResponse;
import org.oenexa.banking.dto.response.TransferResponse;
import org.oenexa.banking.service.BankingService;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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
}
