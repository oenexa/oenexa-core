package org.oenexa.banking.service.impl;

import org.oenexa.banking.dto.request.InitiateTransferRequest;
import org.oenexa.banking.dto.response.IbanValidationResponse;
import org.oenexa.banking.dto.response.TransferResponse;
import org.oenexa.banking.entity.TransferEntity;
import org.oenexa.banking.service.BankingService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;

@Service
public class BankingServiceImpl implements BankingService {

    @Override
    public boolean validateIban(String iban) {
        if (iban == null) {
            return false;
        }
        String cleanIban = iban.replaceAll("\\s+", "").toUpperCase();
        if (cleanIban.length() < 15 || cleanIban.length() > 34) {
            return false;
        }
        return cleanIban.matches("^[A-Z]{2}[0-9A-Z]+$");
    }

    @Override
    public IbanValidationResponse validateIbanStructured(String iban) {
        if (iban == null || iban.trim().isEmpty()) {
            return IbanValidationResponse.builder()
                    .iban(iban)
                    .valid(false)
                    .countryCode(null)
                    .message("IBAN cannot be null or empty")
                    .build();
        }

        String cleanIban = iban.replaceAll("\\s+", "").toUpperCase();
        boolean valid = validateIban(cleanIban);
        String countryCode = cleanIban.length() >= 2 ? cleanIban.substring(0, 2) : null;
        String message = valid ? "IBAN format verified successfully" : "Invalid IBAN format";

        return IbanValidationResponse.builder()
                .iban(cleanIban)
                .valid(valid)
                .countryCode(countryCode)
                .message(message)
                .build();
    }

    @Override
    public TransferResponse initiateTransfer(InitiateTransferRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Transfer request cannot be null");
        }

        TransferEntity entity = initiateTransfer(
                request.getUserId(),
                request.getBankAccountId(),
                request.getBeneficiaryId(),
                request.getAmount(),
                request.getCurrency(),
                request.getDirection(),
                request.getReference()
        );

        return TransferResponse.builder()
                .id(entity.getId())
                .uuid(entity.getUuid())
                .userId(entity.getUserId())
                .bankAccountId(entity.getBankAccountId())
                .beneficiaryId(entity.getBeneficiaryId())
                .amount(entity.getAmount())
                .currency(entity.getCurrency())
                .direction(entity.getDirection())
                .status(entity.getStatus())
                .reference(entity.getReference())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    @Override
    public TransferEntity initiateTransfer(
            Long userId,
            Long bankAccountId,
            Long beneficiaryId,
            BigDecimal amount,
            String currency,
            TransferEntity.TransferDirection direction,
            String reference
    ) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Transfer amount must be positive");
        }
        if (currency == null || currency.trim().isEmpty()) {
            throw new IllegalArgumentException("Currency is required");
        }

        LocalDateTime now = LocalDateTime.now();
        TransferEntity entity = TransferEntity.builder()
                .userId(userId)
                .bankAccountId(bankAccountId)
                .beneficiaryId(beneficiaryId)
                .amount(amount)
                .currency(currency.toUpperCase())
                .direction(direction)
                .status(TransferEntity.TransferStatus.PENDING)
                .reference(reference)
                .build();

        entity.setUuid(UUID.randomUUID().toString());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        entity.setVersion(0L);

        return entity;
    }
}
