package org.oenexa.banking.service;

import org.oenexa.banking.dto.request.InitiateTransferRequest;
import org.oenexa.banking.dto.response.IbanValidationResponse;
import org.oenexa.banking.dto.response.TransferResponse;
import org.oenexa.banking.entity.TransferEntity;

import java.math.BigDecimal;

public interface BankingService {

    /**
     * Initiates a banking transfer using validated enterprise DTO.
     */
    TransferResponse initiateTransfer(InitiateTransferRequest request);

    /**
     * Validates IBAN format and returns structured response.
     */
    IbanValidationResponse validateIbanStructured(String iban);

    /**
     * Legacy IBAN check for boolean validation.
     */
    boolean validateIban(String iban);

    /**
     * Legacy direct parameter transfer initiation.
     */
    TransferEntity initiateTransfer(
            Long userId,
            Long bankAccountId,
            Long beneficiaryId,
            BigDecimal amount,
            String currency,
            TransferEntity.TransferDirection direction,
            String reference
    );
}
