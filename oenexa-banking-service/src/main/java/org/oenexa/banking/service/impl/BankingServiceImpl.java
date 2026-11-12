package org.oenexa.banking.service.impl;

import org.oenexa.banking.dto.request.AddBeneficiaryRequest;
import org.oenexa.banking.dto.request.ConfirmBankDepositRequest;
import org.oenexa.banking.dto.request.InitiateBankWithdrawalRequest;
import org.oenexa.banking.dto.request.InitiateTransferRequest;
import org.oenexa.banking.dto.response.*;
import org.oenexa.banking.entity.BankingRail;
import org.oenexa.banking.entity.TransferEntity;
import org.oenexa.banking.service.BankingService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class BankingServiceImpl implements BankingService {

    private final Map<Long, List<BeneficiaryResponse>> beneficiaryMemoryStore = new HashMap<>();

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

    @Override
    public BankDepositInstructionsDto getDepositInstructions(Long userId, String currency, BankingRail rail) {
        String curr = currency != null ? currency.toUpperCase().trim() : "EUR";
        BankingRail selectedRail = rail;

        if (selectedRail == null) {
            if ("USD".equalsIgnoreCase(curr)) {
                selectedRail = BankingRail.FEDWIRE;
            } else if ("GBP".equalsIgnoreCase(curr)) {
                selectedRail = BankingRail.FASTER_PAYMENTS;
            } else if ("EUR".equalsIgnoreCase(curr)) {
                selectedRail = BankingRail.SEPA_INSTANT;
            } else {
                selectedRail = BankingRail.SWIFT;
            }
        }

        long uid = userId != null ? userId : 1001L;

        if ("EUR".equalsIgnoreCase(curr) || selectedRail == BankingRail.SEPA || selectedRail == BankingRail.SEPA_INSTANT) {
            String virtualIban = String.format("FR763000600001%011d89", uid);
            return BankDepositInstructionsDto.builder()
                    .currency("EUR")
                    .bankingRail(selectedRail)
                    .bankName("BNP Paribas / OENEXA European Treasury")
                    .bankAddress("16 Boulevard des Italiens, 75009 Paris, France")
                    .beneficiaryName("OENEXA DIGITAL ASSET EXCHANGE LTD")
                    .iban(virtualIban)
                    .bicSwift("BNPAFR21XXX")
                    .paymentReference("ONXC-EUR-" + uid)
                    .settlementTime(selectedRail == BankingRail.SEPA_INSTANT ? "Instant (~10 seconds via SEPA Instant)" : "Standard SEPA (1-2 business days)")
                    .minDeposit(new BigDecimal("10.00"))
                    .depositFee(BigDecimal.ZERO)
                    .instructions(List.of(
                            "Send funds only from a bank account registered in your verified legal name.",
                            "MANDATORY: You MUST include your payment reference 'ONXC-EUR-" + uid + "' in the transfer remittance/reference field.",
                            "Third-party deposits and transfers without reference will be returned automatically."
                    ))
                    .build();
        }

        if ("USD".equalsIgnoreCase(curr) || selectedRail == BankingRail.FEDWIRE || selectedRail == BankingRail.ACH) {
            String accNum = String.format("89210048%04d", uid % 10000);
            return BankDepositInstructionsDto.builder()
                    .currency("USD")
                    .bankingRail(selectedRail)
                    .bankName("JPMorgan Chase Bank, N.A.")
                    .bankAddress("270 Park Avenue, New York, NY 10017, United States")
                    .beneficiaryName("OENEXA AMERICAS LLC")
                    .routingNumber("021000021")
                    .accountNumber(accNum)
                    .bicSwift("CHASUS33XXX")
                    .paymentReference("ONXC-USD-" + uid)
                    .settlementTime(selectedRail == BankingRail.FEDWIRE ? "Same-Day Fedwire (~30-60 mins)" : "Standard ACH (1-2 business days)")
                    .minDeposit(new BigDecimal("25.00"))
                    .depositFee(BigDecimal.ZERO)
                    .instructions(List.of(
                            "Wire deposits accepted from all US domestic checking/savings accounts.",
                            "MANDATORY: Include your payment reference 'ONXC-USD-" + uid + "' in wire field 70 (Remittance Info).",
                            "Deposits under non-matching legal names will be rejected pursuant to FinCEN regulations."
                    ))
                    .build();
        }

        if ("GBP".equalsIgnoreCase(curr) || selectedRail == BankingRail.FASTER_PAYMENTS) {
            String accNum = String.format("8291%04d", uid % 10000);
            return BankDepositInstructionsDto.builder()
                    .currency("GBP")
                    .bankingRail(BankingRail.FASTER_PAYMENTS)
                    .bankName("ClearBank Ltd / OENEXA UK")
                    .bankAddress("133 Houndsditch, London EC3A 7BX, United Kingdom")
                    .beneficiaryName("OENEXA GLOBAL (UK) LTD")
                    .sortCode("04-00-04")
                    .accountNumber(accNum)
                    .bicSwift("CLBKGB22XXX")
                    .paymentReference("ONXC-GBP-" + uid)
                    .settlementTime("Instant (~15 seconds via Faster Payments Scheme)")
                    .minDeposit(new BigDecimal("10.00"))
                    .depositFee(BigDecimal.ZERO)
                    .instructions(List.of(
                            "Instant bank transfer via UK Faster Payments Service (FPS).",
                            "MANDATORY: Enter 'ONXC-GBP-" + uid + "' as the payment reference.",
                            "Funds are automatically credited 24/7."
                    ))
                    .build();
        }

        // SWIFT Multi-Currency Fallback
        return BankDepositInstructionsDto.builder()
                .currency(curr)
                .bankingRail(BankingRail.SWIFT)
                .bankName("JPMorgan Chase Bank, N.A. London Branch")
                .bankAddress("25 Bank Street, Canary Wharf, London E14 5JP, UK")
                .beneficiaryName("OENEXA TREASURY SERVICES")
                .iban("GB82CHAS60161331926819")
                .bicSwift("CHASGB2LXXX")
                .paymentReference("ONXC-SWIFT-" + uid)
                .settlementTime("1-3 International Business Days")
                .minDeposit(new BigDecimal("100.00"))
                .depositFee(BigDecimal.ZERO)
                .instructions(List.of(
                        "International SWIFT wire transfer in " + curr + ".",
                        "Enter 'ONXC-SWIFT-" + uid + "' in Field 70 (Remittance Information).",
                        "Intermediary banking fees may apply depending on your originating bank."
                ))
                .build();
    }

    @Override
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

        String depositId = "DEP-BANK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String bankTxRef;
        if (request.getBankingRail() == BankingRail.SEPA || request.getBankingRail() == BankingRail.SEPA_INSTANT) {
            bankTxRef = "SEPA-E2E-" + System.currentTimeMillis();
        } else if (request.getBankingRail() == BankingRail.FEDWIRE || request.getBankingRail() == BankingRail.ACH) {
            bankTxRef = "FED-IMAD-" + System.currentTimeMillis();
        } else {
            bankTxRef = "SWIFT-UETR-" + UUID.randomUUID();
        }

        return BankDepositReceiptDto.builder()
                .depositId(depositId)
                .userId(request.getUserId())
                .amount(request.getAmount())
                .currency(request.getCurrency().toUpperCase())
                .bankingRail(request.getBankingRail())
                .paymentReference(request.getPaymentReference())
                .senderLegalName(request.getSenderLegalName() != null ? request.getSenderLegalName() : "Verified Account Holder")
                .bankTransactionReference(bankTxRef)
                .status("CONFIRMED")
                .creditedAt(LocalDateTime.now())
                .ledgerEntryId(Math.abs(UUID.randomUUID().getMostSignificantBits() % 1000000L) + 1000L)
                .build();
    }

    @Override
    public BankWithdrawalReceiptDto initiateBankWithdrawal(InitiateBankWithdrawalRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Withdrawal request cannot be null");
        }
        if (request.getAmount() == null || request.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must be strictly positive");
        }
        if (request.getBeneficiaryName() == null || request.getBeneficiaryName().trim().isEmpty()) {
            throw new IllegalArgumentException("Beneficiary legal name is required");
        }

        // Validate IBAN if provided
        if (request.getBeneficiaryIban() != null && !request.getBeneficiaryIban().trim().isEmpty()) {
            if (!validateIban(request.getBeneficiaryIban())) {
                throw new IllegalArgumentException("Invalid beneficiary IBAN format");
            }
        }

        // Calculate institutional fee
        BigDecimal fee;
        String settlementTime;
        if (request.getBankingRail() == BankingRail.SEPA_INSTANT) {
            fee = new BigDecimal("1.50");
            settlementTime = "Instant (~10 seconds)";
        } else if (request.getBankingRail() == BankingRail.SEPA) {
            fee = new BigDecimal("1.00");
            settlementTime = "1 Business Day";
        } else if (request.getBankingRail() == BankingRail.FEDWIRE) {
            fee = new BigDecimal("15.00");
            settlementTime = "Same-Day (Cutoff 16:00 EST)";
        } else if (request.getBankingRail() == BankingRail.ACH) {
            fee = new BigDecimal("1.00");
            settlementTime = "1-2 Business Days";
        } else if (request.getBankingRail() == BankingRail.FASTER_PAYMENTS) {
            fee = new BigDecimal("1.00");
            settlementTime = "Instant (~15 seconds)";
        } else {
            fee = new BigDecimal("25.00");
            settlementTime = "1-3 International Business Days";
        }

        if (request.getAmount().compareTo(fee) <= 0) {
            throw new IllegalArgumentException("Withdrawal amount must exceed banking execution fee of " + fee + " " + request.getCurrency());
        }

        BigDecimal netAmount = request.getAmount().subtract(fee);
        String withdrawalId = "WTH-BANK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String endToEndId = "E2E-" + System.currentTimeMillis();
        String uetr = UUID.randomUUID().toString();

        String identifier = request.getBeneficiaryIban() != null && !request.getBeneficiaryIban().trim().isEmpty()
                ? request.getBeneficiaryIban().trim()
                : request.getBeneficiaryAccountNumber();

        return BankWithdrawalReceiptDto.builder()
                .withdrawalId(withdrawalId)
                .userId(request.getUserId())
                .grossAmount(request.getAmount())
                .bankingFee(fee)
                .netAmount(netAmount)
                .currency(request.getCurrency().toUpperCase())
                .bankingRail(request.getBankingRail())
                .beneficiaryName(request.getBeneficiaryName())
                .beneficiaryIdentifier(identifier)
                .beneficiaryBankName(request.getBeneficiaryBankName())
                .endToEndId(endToEndId)
                .uetr(uetr)
                .status("PROCESSING")
                .estimatedSettlement(settlementTime)
                .timestamp(LocalDateTime.now())
                .build();
    }

    @Override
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

        BeneficiaryResponse res = BeneficiaryResponse.builder()
                .id(Math.abs(UUID.randomUUID().getMostSignificantBits() % 100000L) + 1L)
                .userId(request.getUserId())
                .name(request.getName().trim())
                .accountNumber(request.getAccountNumber().replaceAll("\\s+", "").toUpperCase())
                .bankName(request.getBankName())
                .swiftCode(request.getSwiftCode())
                .status("ACTIVE")
                .createdAt(LocalDateTime.now())
                .build();

        beneficiaryMemoryStore.computeIfAbsent(request.getUserId(), k -> new ArrayList<>()).add(res);
        return res;
    }

    @Override
    public List<BeneficiaryResponse> getBeneficiaries(Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        List<BeneficiaryResponse> list = beneficiaryMemoryStore.get(userId);
        if (list == null || list.isEmpty()) {
            // Default sample verified account for institutional showcase
            BeneficiaryResponse sample = BeneficiaryResponse.builder()
                    .id(101L)
                    .userId(userId)
                    .name("Alexander Vance")
                    .accountNumber("FR7630006000011234567890189")
                    .bankName("BNP Paribas")
                    .swiftCode("BNPAFR21XXX")
                    .status("ACTIVE")
                    .createdAt(LocalDateTime.now().minusDays(14))
                    .build();
            return List.of(sample);
        }
        return new ArrayList<>(list);
    }
}
