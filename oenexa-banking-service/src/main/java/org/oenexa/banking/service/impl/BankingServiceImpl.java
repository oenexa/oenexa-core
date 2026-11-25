package org.oenexa.banking.service.impl;

import org.oenexa.banking.dto.request.AddBeneficiaryRequest;
import org.oenexa.banking.dto.request.ConfirmBankDepositRequest;
import org.oenexa.banking.dto.request.InitiateBankWithdrawalRequest;
import org.oenexa.banking.dto.request.InitiateTransferRequest;
import org.oenexa.banking.dto.response.*;
import org.oenexa.banking.entity.BankingRail;
import org.oenexa.banking.entity.BeneficiaryEntity;
import org.oenexa.banking.entity.LedgerEntryEntity;
import org.oenexa.banking.entity.TransferEntity;
import org.oenexa.banking.repository.BankLedgerRepository;
import org.oenexa.banking.repository.BeneficiaryRepository;
import org.oenexa.banking.repository.TransferRepository;
import org.oenexa.banking.service.BankingService;
import org.oenexa.banking.service.helper.BankingValidationAndRailHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Institutional fiat banking service supporting IBAN MOD-97 verification,
 * persisted wire transfers, multi-rail deposit instructions, and ledger entries.
 */
@Service
public class BankingServiceImpl implements BankingService {

    private final BeneficiaryRepository beneficiaryRepository;
    private final TransferRepository transferRepository;
    private final BankLedgerRepository bankLedgerRepository;
    private final BankingValidationAndRailHelper helper;

    public BankingServiceImpl(
            BeneficiaryRepository beneficiaryRepository,
            TransferRepository transferRepository,
            BankLedgerRepository bankLedgerRepository
    ) {
        this(beneficiaryRepository, transferRepository, bankLedgerRepository, new BankingValidationAndRailHelper());
    }

    @Autowired
    public BankingServiceImpl(
            BeneficiaryRepository beneficiaryRepository,
            TransferRepository transferRepository,
            BankLedgerRepository bankLedgerRepository,
            BankingValidationAndRailHelper helper
    ) {
        this.beneficiaryRepository = beneficiaryRepository;
        this.transferRepository = transferRepository;
        this.bankLedgerRepository = bankLedgerRepository;
        this.helper = helper;
    }

    @Override
    public boolean validateIban(String iban) {
        return helper.validateIban(iban);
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
        String cleanIban = helper.normalizeIban(iban);
        boolean valid = helper.validateIban(cleanIban);
        String countryCode = cleanIban.substring(0, 2);
        String message = valid ? "IBAN format verified successfully" : "Invalid IBAN format";
        return IbanValidationResponse.builder()
                .iban(cleanIban)
                .valid(valid)
                .countryCode(countryCode)
                .message(message)
                .build();
    }

    @Override
    @Transactional
    public TransferResponse initiateTransfer(InitiateTransferRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Transfer request cannot be null");
        }
        TransferEntity saved = initiateTransfer(
                request.getUserId(),
                request.getBankAccountId(),
                request.getBeneficiaryId(),
                request.getAmount(),
                request.getCurrency(),
                request.getDirection(),
                request.getReference()
        );
        return TransferResponse.builder()
                .id(saved.getId())
                .uuid(saved.getUuid())
                .userId(saved.getUserId())
                .bankAccountId(saved.getBankAccountId())
                .beneficiaryId(saved.getBeneficiaryId())
                .amount(saved.getAmount())
                .currency(saved.getCurrency())
                .direction(saved.getDirection())
                .status(saved.getStatus())
                .reference(saved.getReference())
                .createdAt(saved.getCreatedAt())
                .updatedAt(saved.getUpdatedAt())
                .build();
    }

    @Override
    @Transactional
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
        if (reference != null && !reference.isBlank()) {
            var existing = transferRepository.findByReference(reference);
            if (existing.isPresent()) {
                return existing.get();
            }
        }
        LocalDateTime now = LocalDateTime.now();
        TransferEntity entity = TransferEntity.builder()
                .userId(userId)
                .bankAccountId(bankAccountId)
                .beneficiaryId(beneficiaryId)
                .amount(amount)
                .currency(currency.trim().toUpperCase(Locale.ROOT))
                .direction(direction)
                .status(TransferEntity.TransferStatus.PENDING)
                .reference(reference)
                .build();
        entity.setUuid(UUID.randomUUID().toString());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        entity.setVersion(0L);
        return transferRepository.save(entity);
    }

    @Override
    public BankDepositInstructionsDto getDepositInstructions(Long userId, String currency, BankingRail rail) {
        String curr = currency != null ? currency.toUpperCase(Locale.ROOT).trim() : "EUR";
        BankingRail selectedRail = helper.resolveDefaultRail(curr, rail);
        long uid = userId != null ? userId : 1001L;
        return helper.buildDepositInstructions(uid, curr, selectedRail);
    }

    @Override
    @Transactional
    public BankDepositReceiptDto confirmBankDeposit(ConfirmBankDepositRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Bank deposit request cannot be null");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Deposit amount must be strictly positive");
        }
        if (request.getCurrency() == null || request.getCurrency().trim().isEmpty()) {
            throw new IllegalArgumentException("Currency is required");
        }
        String depositId = "DEP-BANK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String bankTxRef = helper.buildBankTransactionReference(request.getBankingRail(), UUID.randomUUID().toString());
        String normalizedCurrency = request.getCurrency().trim().toUpperCase(Locale.ROOT);
        LocalDateTime now = LocalDateTime.now();

        LedgerEntryEntity entry = LedgerEntryEntity.builder()
                .accountId(request.getUserId())
                .amount(request.getAmount())
                .currency(normalizedCurrency)
                .type(LedgerEntryEntity.LedgerType.CREDIT)
                .description("BANK_DEPOSIT:" + bankTxRef)
                .build();
        entry.setUuid(UUID.randomUUID().toString());
        entry.setCreatedAt(now);
        entry.setUpdatedAt(now);
        LedgerEntryEntity savedEntry = bankLedgerRepository.save(entry);

        return BankDepositReceiptDto.builder()
                .depositId(depositId)
                .userId(request.getUserId())
                .amount(request.getAmount())
                .currency(normalizedCurrency)
                .bankingRail(request.getBankingRail())
                .paymentReference(request.getPaymentReference())
                .senderLegalName(request.getSenderLegalName() != null ? request.getSenderLegalName() : "Verified Account Holder")
                .bankTransactionReference(bankTxRef)
                .status("CONFIRMED")
                .creditedAt(now)
                .ledgerEntryId(savedEntry.getId())
                .build();
    }

    @Override
    @Transactional
    public BankWithdrawalReceiptDto initiateBankWithdrawal(InitiateBankWithdrawalRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Withdrawal request cannot be null");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be strictly positive");
        }
        if (request.getCurrency() == null || request.getCurrency().trim().isEmpty()) {
            throw new IllegalArgumentException("Currency is required");
        }
        if (request.getBeneficiaryName() == null || request.getBeneficiaryName().trim().isEmpty()) {
            throw new IllegalArgumentException("Beneficiary legal name is required");
        }
        if (request.getBeneficiaryIban() != null && !request.getBeneficiaryIban().trim().isEmpty()
                && !validateIban(request.getBeneficiaryIban())) {
            throw new IllegalArgumentException("Invalid beneficiary IBAN format");
        }

        BankingValidationAndRailHelper.RailQuote quote = helper.resolveWithdrawalQuote(request.getBankingRail());
        if (request.getAmount().compareTo(quote.fee()) <= 0) {
            throw new IllegalArgumentException(
                    "Withdrawal amount must exceed banking execution fee of " + quote.fee() + " " + request.getCurrency());
        }

        String normalizedCurrency = request.getCurrency().trim().toUpperCase(Locale.ROOT);
        LocalDateTime now = LocalDateTime.now();
        LedgerEntryEntity debit = LedgerEntryEntity.builder()
                .accountId(request.getUserId())
                .amount(request.getAmount())
                .currency(normalizedCurrency)
                .type(LedgerEntryEntity.LedgerType.DEBIT)
                .description("BANK_WITHDRAWAL:" + request.getBeneficiaryName().trim())
                .build();
        debit.setUuid(UUID.randomUUID().toString());
        debit.setCreatedAt(now);
        debit.setUpdatedAt(now);
        bankLedgerRepository.save(debit);

        String withdrawalId = "WTH-BANK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String identifier = request.getBeneficiaryIban() != null && !request.getBeneficiaryIban().trim().isEmpty()
                ? request.getBeneficiaryIban().trim()
                : request.getBeneficiaryAccountNumber();

        return BankWithdrawalReceiptDto.builder()
                .withdrawalId(withdrawalId)
                .userId(request.getUserId())
                .grossAmount(request.getAmount())
                .bankingFee(quote.fee())
                .netAmount(request.getAmount().subtract(quote.fee()))
                .currency(normalizedCurrency)
                .bankingRail(request.getBankingRail())
                .beneficiaryName(request.getBeneficiaryName())
                .beneficiaryIdentifier(identifier)
                .beneficiaryBankName(request.getBeneficiaryBankName())
                .endToEndId("E2E-" + System.currentTimeMillis())
                .uetr(UUID.randomUUID().toString())
                .status("PROCESSING")
                .estimatedSettlement(quote.settlementTime())
                .timestamp(now)
                .build();
    }

    @Override
    @Transactional
    public BeneficiaryResponse addBeneficiary(AddBeneficiaryRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Beneficiary request cannot be null");
        }
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("Beneficiary name is required");
        }
        if (request.getAccountNumber() == null || request.getAccountNumber().trim().isEmpty()) {
            throw new IllegalArgumentException("Account number / IBAN is required");
        }

        LocalDateTime now = LocalDateTime.now();
        BeneficiaryEntity entity = BeneficiaryEntity.builder()
                .userId(request.getUserId())
                .name(request.getName().trim())
                .accountNumber(helper.normalizeIban(request.getAccountNumber()))
                .bankName(request.getBankName())
                .swiftCode(request.getSwiftCode())
                .status(BeneficiaryEntity.BeneficiaryStatus.ACTIVE)
                .build();
        entity.setUuid(UUID.randomUUID().toString());
        entity.setCreatedAt(now);
        entity.setUpdatedAt(now);
        BeneficiaryEntity saved = beneficiaryRepository.save(entity);
        return toBeneficiaryResponse(saved);
    }

    @Override
    public List<BeneficiaryResponse> getBeneficiaries(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        return beneficiaryRepository.findByUserId(userId).stream()
                .map(BankingServiceImpl::toBeneficiaryResponse)
                .toList();
    }

    private static BeneficiaryResponse toBeneficiaryResponse(BeneficiaryEntity entity) {
        return BeneficiaryResponse.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .name(entity.getName())
                .accountNumber(entity.getAccountNumber())
                .bankName(entity.getBankName())
                .swiftCode(entity.getSwiftCode())
                .status(entity.getStatus().name())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
