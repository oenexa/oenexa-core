package org.oenexa.banking.service;

import org.oenexa.banking.dto.request.AddBeneficiaryRequest;
import org.oenexa.banking.dto.request.ConfirmBankDepositRequest;
import org.oenexa.banking.dto.request.InitiateBankWithdrawalRequest;
import org.oenexa.banking.dto.request.InitiateTransferRequest;
import org.oenexa.banking.dto.response.*;
import org.oenexa.banking.entity.BankingRail;
import org.oenexa.banking.entity.TransferEntity;

import java.math.BigDecimal;
import java.util.List;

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

    /**
     * Returns dedicated fiat bank deposit instructions for the user.
     */
    BankDepositInstructionsDto getDepositInstructions(Long userId, String currency, BankingRail rail);

    /**
     * Confirms and credits an incoming bank transfer / wire deposit into user ledger.
     */
    BankDepositReceiptDto confirmBankDeposit(ConfirmBankDepositRequest request);

    /**
     * Initiates an outbound fiat bank wire withdrawal (SEPA, Fedwire, ACH, FPS, SWIFT).
     */
    BankWithdrawalReceiptDto initiateBankWithdrawal(InitiateBankWithdrawalRequest request);

    /**
     * Adds a new verified beneficiary bank account for the user.
     */
    BeneficiaryResponse addBeneficiary(AddBeneficiaryRequest request);

    /**
     * Retrieves all verified beneficiary bank accounts for the user.
     */
    List<BeneficiaryResponse> getBeneficiaries(Long userId);
}
