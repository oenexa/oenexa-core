package org.oenexa.banking.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.banking.dto.request.AddBeneficiaryRequest;
import org.oenexa.banking.dto.request.ConfirmBankDepositRequest;
import org.oenexa.banking.dto.request.InitiateBankWithdrawalRequest;
import org.oenexa.banking.dto.request.InitiateTransferRequest;
import org.oenexa.banking.dto.response.*;
import org.oenexa.banking.entity.BankingRail;
import org.oenexa.banking.entity.LedgerEntryEntity;
import org.oenexa.banking.entity.TransferEntity;
import org.oenexa.banking.repository.fake.InMemoryBankLedgerRepository;
import org.oenexa.banking.repository.fake.InMemoryBeneficiaryRepository;
import org.oenexa.banking.repository.fake.InMemoryTransferRepository;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BankingServiceImpl BDD Test Suite - Zero Mockito")
class BankingServiceImplTest {

    private InMemoryBeneficiaryRepository beneficiaryRepository;
    private InMemoryTransferRepository transferRepository;
    private InMemoryBankLedgerRepository ledgerRepository;
    private BankingServiceImpl bankingService;

    @BeforeEach
    void setUp() {
        beneficiaryRepository = new InMemoryBeneficiaryRepository();
        transferRepository = new InMemoryTransferRepository();
        ledgerRepository = new InMemoryBankLedgerRepository();
        bankingService = new BankingServiceImpl(beneficiaryRepository, transferRepository, ledgerRepository);
    }

    @Test
    @DisplayName("Given valid, malformed, and bad-checksum IBANs, When validateIban runs, Then enforce ISO 13616 MOD-97")
    void testValidateIban() {
        // Given / When / Then
        assertTrue(bankingService.validateIban("GB82WEST12345698765432"));
        assertTrue(bankingService.validateIban("de89370400440532013000"));
        assertTrue(bankingService.validateIban("FR1420041010050500013M02606"));
        assertTrue(bankingService.validateIban(" GB 82 WEST 1234 5698 7654 32 "));

        assertFalse(bankingService.validateIban(null));
        assertFalse(bankingService.validateIban(""));
        assertFalse(bankingService.validateIban("GB12"));
        assertFalse(bankingService.validateIban("GB82WEST1234569876543212345678901234567890"));
        assertFalse(bankingService.validateIban("1282WEST12345698765432"));
        assertFalse(bankingService.validateIban("GB--WEST12345698765432"));
        assertFalse(bankingService.validateIban("GB83WEST12345698765432"));
    }

    @Test
    @DisplayName("Given IBAN strings, When validateIbanStructured runs, Then return structured verification DTO")
    void testValidateIbanStructured() {
        // Given / When
        IbanValidationResponse nullRes = bankingService.validateIbanStructured(null);
        IbanValidationResponse emptyRes = bankingService.validateIbanStructured("   ");
        IbanValidationResponse validRes = bankingService.validateIbanStructured("GB82WEST12345698765432");
        IbanValidationResponse invalidRes = bankingService.validateIbanStructured("XX123456");

        // Then
        assertFalse(nullRes.isValid());
        assertEquals("IBAN cannot be null or empty", nullRes.getMessage());
        assertFalse(emptyRes.isValid());
        assertTrue(validRes.isValid());
        assertEquals("GB", validRes.getCountryCode());
        assertEquals("IBAN format verified successfully", validRes.getMessage());
        assertFalse(invalidRes.isValid());
        assertEquals("XX", invalidRes.getCountryCode());
        assertEquals("Invalid IBAN format", invalidRes.getMessage());
    }

    @Test
    @DisplayName("Given transfer request and duplicate reference, When initiateTransfer executes, Then persist idempotently")
    void testInitiateTransferLifecycleAndValidations() {
        // Given
        InitiateTransferRequest req = InitiateTransferRequest.builder()
                .userId(1L)
                .bankAccountId(2L)
                .beneficiaryId(3L)
                .amount(new BigDecimal("250.50"))
                .currency("USD")
                .direction(TransferEntity.TransferDirection.INBOUND)
                .reference("DEP-777")
                .build();

        // When
        TransferResponse first = bankingService.initiateTransfer(req);
        TransferResponse duplicate = bankingService.initiateTransfer(req);
        TransferEntity blankRef = bankingService.initiateTransfer(
                10L, 20L, 30L, new BigDecimal("500.00"), "eur", TransferEntity.TransferDirection.OUTBOUND, "  ");
        TransferEntity nullRef = bankingService.initiateTransfer(
                10L, 20L, 30L, new BigDecimal("50.00"), "eur", TransferEntity.TransferDirection.OUTBOUND, null);

        // Then
        assertEquals(first.getUuid(), duplicate.getUuid());
        assertEquals("EUR", blankRef.getCurrency());
        assertEquals(TransferEntity.TransferStatus.PENDING, nullRef.getStatus());
        assertEquals(3L, transferRepository.count());
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateTransfer((InitiateTransferRequest) null));
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateTransfer(1L, 1L, 2L, null, "USD", TransferEntity.TransferDirection.INBOUND, "R"));
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateTransfer(1L, 1L, 2L, BigDecimal.ZERO, "USD", TransferEntity.TransferDirection.INBOUND, "R"));
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateTransfer(1L, 1L, 2L, new BigDecimal("-1"), "USD", TransferEntity.TransferDirection.INBOUND, "R"));
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateTransfer(1L, 1L, 2L, BigDecimal.TEN, null, TransferEntity.TransferDirection.INBOUND, "R"));
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateTransfer(1L, 1L, 2L, BigDecimal.TEN, "  ", TransferEntity.TransferDirection.INBOUND, "R"));
    }

    @Test
    @DisplayName("Given currencies and optional rails, When getDepositInstructions called, Then cover EUR, USD, GBP, and SWIFT instructions")
    void testGetDepositInstructions_AllRails() {
        // When
        BankDepositInstructionsDto defaultEur = bankingService.getDepositInstructions(null, null, null);
        BankDepositInstructionsDto sepaStd = bankingService.getDepositInstructions(42L, "EUR", BankingRail.SEPA);
        BankDepositInstructionsDto usdFedwire = bankingService.getDepositInstructions(100L, "USD", null);
        BankDepositInstructionsDto usdAch = bankingService.getDepositInstructions(100L, "CHF", BankingRail.ACH);
        BankDepositInstructionsDto gbpFps = bankingService.getDepositInstructions(200L, "GBP", null);
        BankDepositInstructionsDto swiftFallback = bankingService.getDepositInstructions(300L, "CHF", null);

        // Then
        assertEquals(BankingRail.SEPA_INSTANT, defaultEur.getBankingRail());
        assertTrue(defaultEur.getIban().startsWith("FR76"));
        assertTrue(sepaStd.getSettlementTime().contains("Standard SEPA"));
        assertEquals(BankingRail.FEDWIRE, usdFedwire.getBankingRail());
        assertTrue(usdAch.getSettlementTime().contains("Standard ACH"));
        assertEquals("04-00-04", gbpFps.getSortCode());
        assertEquals(BankingRail.SWIFT, swiftFallback.getBankingRail());
        assertEquals("GB82CHAS60161331926819", swiftFallback.getIban());
    }

    @Test
    @DisplayName("Given bank deposit confirmations across rails, When confirmBankDeposit runs, Then persist ledger credit")
    void testConfirmBankDeposit_AllRailsAndValidations() {
        // When
        BankDepositReceiptDto sepa = bankingService.confirmBankDeposit(ConfirmBankDepositRequest.builder()
                .userId(50L).amount(new BigDecimal("1500.00")).currency("EUR")
                .bankingRail(BankingRail.SEPA).paymentReference("ONXC-EUR-50")
                .senderLegalName("Claire Moreau").build());
        BankDepositReceiptDto ach = bankingService.confirmBankDeposit(ConfirmBankDepositRequest.builder()
                .userId(50L).amount(new BigDecimal("250.00")).currency("USD")
                .bankingRail(BankingRail.ACH).paymentReference("ONXC-USD-50")
                .senderLegalName(null).build());
        BankDepositReceiptDto swift = bankingService.confirmBankDeposit(ConfirmBankDepositRequest.builder()
                .userId(50L).amount(new BigDecimal("900.00")).currency("GBP")
                .bankingRail(BankingRail.FASTER_PAYMENTS).paymentReference("ONXC-GBP-50").build());

        // Then
        assertTrue(sepa.getBankTransactionReference().startsWith("SEPA-E2E-"));
        assertTrue(ach.getBankTransactionReference().startsWith("FED-IMAD-"));
        assertEquals("Verified Account Holder", ach.getSenderLegalName());
        assertTrue(swift.getBankTransactionReference().startsWith("SWIFT-UETR-"));
        assertEquals(3L, ledgerRepository.count());
        assertEquals(LedgerEntryEntity.LedgerType.CREDIT, ledgerRepository.findById(sepa.getLedgerEntryId()).orElseThrow().getType());

        assertThrows(IllegalArgumentException.class, () -> bankingService.confirmBankDeposit(null));
        assertThrows(IllegalArgumentException.class, () -> bankingService.confirmBankDeposit(
                ConfirmBankDepositRequest.builder().amount(null).currency("EUR").build()));
        assertThrows(IllegalArgumentException.class, () -> bankingService.confirmBankDeposit(
                ConfirmBankDepositRequest.builder().amount(BigDecimal.ZERO).currency("EUR").build()));
        assertThrows(IllegalArgumentException.class, () -> bankingService.confirmBankDeposit(
                ConfirmBankDepositRequest.builder().amount(BigDecimal.TEN).currency(" ").build()));
    }

    @Test
    @DisplayName("Given bank withdrawal requests across all rails, When initiateBankWithdrawal runs, Then calculate fees and record debit")
    void testInitiateBankWithdrawal_AllRailsAndValidations() {
        // When
        BankWithdrawalReceiptDto sepaInst = bankingService.initiateBankWithdrawal(InitiateBankWithdrawalRequest.builder()
                .userId(50L).amount(new BigDecimal("1000.00")).currency("EUR")
                .bankingRail(BankingRail.SEPA_INSTANT).beneficiaryName("Claire Moreau")
                .beneficiaryIban("FR7630006000011234567890189").beneficiaryBankName("BNP Paribas").build());
        BankWithdrawalReceiptDto sepa = bankingService.initiateBankWithdrawal(InitiateBankWithdrawalRequest.builder()
                .userId(50L).amount(new BigDecimal("100.00")).currency("EUR")
                .bankingRail(BankingRail.SEPA).beneficiaryName("Claire Moreau")
                .beneficiaryIban(" ").beneficiaryAccountNumber("ACC-100").build());
        BankWithdrawalReceiptDto fedwire = bankingService.initiateBankWithdrawal(InitiateBankWithdrawalRequest.builder()
                .userId(50L).amount(new BigDecimal("100.00")).currency("USD")
                .bankingRail(BankingRail.FEDWIRE).beneficiaryName("John Doe").beneficiaryAccountNumber("ACC-200").build());
        BankWithdrawalReceiptDto ach = bankingService.initiateBankWithdrawal(InitiateBankWithdrawalRequest.builder()
                .userId(50L).amount(new BigDecimal("100.00")).currency("USD")
                .bankingRail(BankingRail.ACH).beneficiaryName("John Doe").beneficiaryAccountNumber("ACC-300").build());
        BankWithdrawalReceiptDto fps = bankingService.initiateBankWithdrawal(InitiateBankWithdrawalRequest.builder()
                .userId(50L).amount(new BigDecimal("100.00")).currency("GBP")
                .bankingRail(BankingRail.FASTER_PAYMENTS).beneficiaryName("Jane Doe").beneficiaryAccountNumber("ACC-400").build());
        BankWithdrawalReceiptDto swift = bankingService.initiateBankWithdrawal(InitiateBankWithdrawalRequest.builder()
                .userId(50L).amount(new BigDecimal("100.00")).currency("CHF")
                .bankingRail(null).beneficiaryName("Hans").beneficiaryAccountNumber("ACC-500").build());

        // Then
        assertEquals(new BigDecimal("1.50"), sepaInst.getBankingFee());
        assertEquals(new BigDecimal("1.00"), sepa.getBankingFee());
        assertEquals("ACC-100", sepa.getBeneficiaryIdentifier());
        assertEquals(new BigDecimal("15.00"), fedwire.getBankingFee());
        assertEquals(new BigDecimal("1.00"), ach.getBankingFee());
        assertEquals(new BigDecimal("1.00"), fps.getBankingFee());
        assertEquals(new BigDecimal("25.00"), swift.getBankingFee());
        assertEquals(6L, ledgerRepository.count());

        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateBankWithdrawal(null));
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateBankWithdrawal(
                InitiateBankWithdrawalRequest.builder().amount(BigDecimal.ZERO).currency("EUR").beneficiaryName("A").build()));
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateBankWithdrawal(
                InitiateBankWithdrawalRequest.builder().amount(BigDecimal.TEN).currency(" ").beneficiaryName("A").build()));
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateBankWithdrawal(
                InitiateBankWithdrawalRequest.builder().amount(BigDecimal.TEN).currency("EUR").beneficiaryName(" ").build()));
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateBankWithdrawal(
                InitiateBankWithdrawalRequest.builder().amount(new BigDecimal("1.00")).currency("EUR")
                        .bankingRail(BankingRail.SEPA_INSTANT).beneficiaryName("A").build()));
        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateBankWithdrawal(
                InitiateBankWithdrawalRequest.builder().amount(new BigDecimal("500.00")).currency("EUR")
                        .bankingRail(BankingRail.SEPA).beneficiaryName("A").beneficiaryIban("INVALID-IBAN").build()));
    }

    @Test
    @DisplayName("Given beneficiary add/query requests, When stored and fetched, Then persist without fake sample beneficiaries")
    void testBeneficiaries_AddGetAndValidations() {
        // When
        assertTrue(bankingService.getBeneficiaries(null).isEmpty());
        assertTrue(bankingService.getBeneficiaries(999L).isEmpty());

        BeneficiaryResponse added = bankingService.addBeneficiary(AddBeneficiaryRequest.builder()
                .userId(99L).name("Claire Moreau").accountNumber("FR76 3000 6000 0112 3456 7890 189")
                .bankName("BNP Paribas").swiftCode("BNPAFR21XXX").currency("EUR").country("FR").build());
        List<BeneficiaryResponse> list = bankingService.getBeneficiaries(99L);

        // Then
        assertEquals("ACTIVE", added.getStatus());
        assertEquals("FR7630006000011234567890189", added.getAccountNumber());
        assertEquals(1, list.size());
        assertEquals(added.getId(), list.getFirst().getId());

        assertThrows(IllegalArgumentException.class, () -> bankingService.addBeneficiary(null));
        assertThrows(IllegalArgumentException.class, () -> bankingService.addBeneficiary(
                AddBeneficiaryRequest.builder().name(" ").accountNumber("DE89370400440532013000").build()));
        assertThrows(IllegalArgumentException.class, () -> bankingService.addBeneficiary(
                AddBeneficiaryRequest.builder().name("Valid Name").accountNumber(" ").build()));
    }
}
