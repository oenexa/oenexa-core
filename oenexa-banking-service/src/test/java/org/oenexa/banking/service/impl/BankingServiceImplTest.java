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
import org.oenexa.banking.entity.TransferEntity;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BankingServiceImpl Test Suite - Zero Mockito")
class BankingServiceImplTest {

    private BankingServiceImpl bankingService;

    @BeforeEach
    void setUp() {
        bankingService = new BankingServiceImpl();
    }

    @Test
    @DisplayName("Given valid and invalid IBAN strings, When validateIban is invoked, Then return true only for valid IBAN formats")
    void testValidateIban() {
        // Valid IBANs
        assertTrue(bankingService.validateIban("GB82WEST12345698765432"));
        assertTrue(bankingService.validateIban("de89370400440532013000"));
        assertTrue(bankingService.validateIban("FR1420041010050500013M02606"));
        assertTrue(bankingService.validateIban(" GB 82 WEST 1234 5698 7654 32 "));

        // Invalid IBANs
        assertFalse(bankingService.validateIban(null));
        assertFalse(bankingService.validateIban(""));
        assertFalse(bankingService.validateIban("GB12")); // Too short (< 15)
        assertFalse(bankingService.validateIban("GB82WEST1234569876543212345678901234567890")); // Too long (> 34)
        assertFalse(bankingService.validateIban("1282WEST12345698765432")); // Doesn't start with 2 letters
        assertFalse(bankingService.validateIban("GB--WEST12345698765432")); // Contains invalid characters
    }

    @Test
    @DisplayName("Given various IBAN strings, When validateIbanStructured is invoked, Then return structured DTO response")
    void testValidateIbanStructured() {
        // Null or empty
        IbanValidationResponse nullRes = bankingService.validateIbanStructured(null);
        assertNotNull(nullRes);
        assertFalse(nullRes.isValid());
        assertEquals("IBAN cannot be null or empty", nullRes.getMessage());

        IbanValidationResponse emptyRes = bankingService.validateIbanStructured("   ");
        assertNotNull(emptyRes);
        assertFalse(emptyRes.isValid());

        // Valid
        IbanValidationResponse validRes = bankingService.validateIbanStructured("GB82WEST12345698765432");
        assertNotNull(validRes);
        assertTrue(validRes.isValid());
        assertEquals("GB", validRes.getCountryCode());
        assertEquals("GB82WEST12345698765432", validRes.getIban());
        assertEquals("IBAN format verified successfully", validRes.getMessage());

        // Invalid structure
        IbanValidationResponse invalidRes = bankingService.validateIbanStructured("XX123456");
        assertNotNull(invalidRes);
        assertFalse(invalidRes.isValid());
        assertEquals("Invalid IBAN format", invalidRes.getMessage());
    }

    @Test
    @DisplayName("Given valid parameters, When legacy initiateTransfer is called, Then TransferEntity is built with PENDING status")
    void testLegacyInitiateTransfer() {
        TransferEntity entity = bankingService.initiateTransfer(
                10L, 20L, 30L,
                new BigDecimal("500.00"),
                "eur",
                TransferEntity.TransferDirection.OUTBOUND,
                "REF-TEST-99"
        );

        assertNotNull(entity);
        assertEquals(10L, entity.getUserId());
        assertEquals(20L, entity.getBankAccountId());
        assertEquals(30L, entity.getBeneficiaryId());
        assertEquals(new BigDecimal("500.00"), entity.getAmount());
        assertEquals("EUR", entity.getCurrency());
        assertEquals(TransferEntity.TransferDirection.OUTBOUND, entity.getDirection());
        assertEquals(TransferEntity.TransferStatus.PENDING, entity.getStatus());
        assertEquals("REF-TEST-99", entity.getReference());
        assertNotNull(entity.getUuid());
        assertNotNull(entity.getCreatedAt());
        assertNotNull(entity.getUpdatedAt());
        assertEquals(0L, entity.getVersion());
    }

    @Test
    @DisplayName("Given valid InitiateTransferRequest, When initiateTransfer is called, Then TransferResponse is returned")
    void testInitiateTransfer_Dto() {
        InitiateTransferRequest request = InitiateTransferRequest.builder()
                .userId(1L)
                .bankAccountId(2L)
                .beneficiaryId(3L)
                .amount(new BigDecimal("250.50"))
                .currency("USD")
                .direction(TransferEntity.TransferDirection.INBOUND)
                .reference("DEP-777")
                .build();

        TransferResponse response = bankingService.initiateTransfer(request);

        assertNotNull(response);
        assertEquals(1L, response.getUserId());
        assertEquals(2L, response.getBankAccountId());
        assertEquals(3L, response.getBeneficiaryId());
        assertEquals(new BigDecimal("250.50"), response.getAmount());
        assertEquals("USD", response.getCurrency());
        assertEquals(TransferEntity.TransferDirection.INBOUND, response.getDirection());
        assertEquals(TransferEntity.TransferStatus.PENDING, response.getStatus());
        assertEquals("DEP-777", response.getReference());
        assertNotNull(response.getUuid());
        assertNotNull(response.getCreatedAt());
    }

    @Test
    @DisplayName("Given null InitiateTransferRequest, When initiateTransfer is called, Then throw IllegalArgumentException")
    void testInitiateTransfer_NullRequest() {
        assertThrows(IllegalArgumentException.class, () ->
                bankingService.initiateTransfer((InitiateTransferRequest) null));
    }

    @Test
    @DisplayName("Given invalid transfer amount or currency, When initiateTransfer is called, Then IllegalArgumentException is thrown")
    void testInitiateTransfer_Validation() {
        assertThrows(IllegalArgumentException.class, () ->
                bankingService.initiateTransfer(1L, 1L, 2L, null, "USD", TransferEntity.TransferDirection.INBOUND, "REF"));

        assertThrows(IllegalArgumentException.class, () ->
                bankingService.initiateTransfer(1L, 1L, 2L, BigDecimal.ZERO, "USD", TransferEntity.TransferDirection.INBOUND, "REF"));

        assertThrows(IllegalArgumentException.class, () ->
                bankingService.initiateTransfer(1L, 1L, 2L, new BigDecimal("-50.00"), "USD", TransferEntity.TransferDirection.INBOUND, "REF"));

        assertThrows(IllegalArgumentException.class, () ->
                bankingService.initiateTransfer(1L, 1L, 2L, new BigDecimal("50.00"), null, TransferEntity.TransferDirection.INBOUND, "REF"));

        assertThrows(IllegalArgumentException.class, () ->
                bankingService.initiateTransfer(1L, 1L, 2L, new BigDecimal("50.00"), "   ", TransferEntity.TransferDirection.INBOUND, "REF"));
    }

    @Test
    @DisplayName("Given currency EUR, When getDepositInstructions is called, Then return SEPA instructions with Virtual IBAN and payment reference")
    void testGetDepositInstructions_EUR_SEPA() {
        BankDepositInstructionsDto dto = bankingService.getDepositInstructions(42L, "EUR", BankingRail.SEPA_INSTANT);

        assertNotNull(dto);
        assertEquals("EUR", dto.getCurrency());
        assertEquals(BankingRail.SEPA_INSTANT, dto.getBankingRail());
        assertNotNull(dto.getIban());
        assertTrue(dto.getIban().startsWith("FR76"));
        assertEquals("BNPAFR21XXX", dto.getBicSwift());
        assertEquals("ONXC-EUR-42", dto.getPaymentReference());
        assertEquals(BigDecimal.ZERO, dto.getDepositFee());
        assertFalse(dto.getInstructions().isEmpty());
    }

    @Test
    @DisplayName("Given currency USD, When getDepositInstructions is called, Then return Fedwire/ACH routing numbers and account number")
    void testGetDepositInstructions_USD_Fedwire() {
        BankDepositInstructionsDto dto = bankingService.getDepositInstructions(100L, "USD", BankingRail.FEDWIRE);

        assertNotNull(dto);
        assertEquals("USD", dto.getCurrency());
        assertEquals(BankingRail.FEDWIRE, dto.getBankingRail());
        assertEquals("021000021", dto.getRoutingNumber());
        assertNotNull(dto.getAccountNumber());
        assertEquals("ONXC-USD-100", dto.getPaymentReference());
        assertEquals("JPMorgan Chase Bank, N.A.", dto.getBankName());
    }

    @Test
    @DisplayName("Given currency GBP, When getDepositInstructions is called, Then return UK Faster Payments sort code and account number")
    void testGetDepositInstructions_GBP_FPS() {
        BankDepositInstructionsDto dto = bankingService.getDepositInstructions(200L, "GBP", BankingRail.FASTER_PAYMENTS);

        assertNotNull(dto);
        assertEquals("GBP", dto.getCurrency());
        assertEquals("04-00-04", dto.getSortCode());
        assertEquals("ONXC-GBP-200", dto.getPaymentReference());
        assertTrue(dto.getSettlementTime().contains("Faster Payments"));
    }

    @Test
    @DisplayName("Given valid ConfirmBankDepositRequest, When confirmBankDeposit is called, Then return CONFIRMED receipt with transaction reference")
    void testConfirmBankDeposit_Success() {
        ConfirmBankDepositRequest req = ConfirmBankDepositRequest.builder()
                .userId(50L)
                .amount(new BigDecimal("1500.00"))
                .currency("EUR")
                .bankingRail(BankingRail.SEPA_INSTANT)
                .paymentReference("ONXC-EUR-50")
                .senderLegalName("Alexander Vance")
                .senderIban("FR7630006000011234567890189")
                .senderBankName("BNP Paribas")
                .build();

        BankDepositReceiptDto receipt = bankingService.confirmBankDeposit(req);

        assertNotNull(receipt);
        assertTrue(receipt.getDepositId().startsWith("DEP-BANK-"));
        assertEquals(50L, receipt.getUserId());
        assertEquals(new BigDecimal("1500.00"), receipt.getAmount());
        assertEquals("EUR", receipt.getCurrency());
        assertEquals(BankingRail.SEPA_INSTANT, receipt.getBankingRail());
        assertEquals("CONFIRMED", receipt.getStatus());
        assertTrue(receipt.getBankTransactionReference().startsWith("SEPA-E2E-"));
        assertNotNull(receipt.getCreditedAt());
        assertNotNull(receipt.getLedgerEntryId());
    }

    @Test
    @DisplayName("Given valid InitiateBankWithdrawalRequest, When initiateBankWithdrawal is called, Then calculate fee, deduct, and return PROCESSING receipt")
    void testInitiateBankWithdrawal_Success() {
        InitiateBankWithdrawalRequest req = InitiateBankWithdrawalRequest.builder()
                .userId(50L)
                .amount(new BigDecimal("1000.00"))
                .currency("EUR")
                .bankingRail(BankingRail.SEPA_INSTANT)
                .beneficiaryName("Alexander Vance")
                .beneficiaryIban("FR7630006000011234567890189")
                .beneficiaryBankName("BNP Paribas")
                .twoFactorPin("123456")
                .build();

        BankWithdrawalReceiptDto receipt = bankingService.initiateBankWithdrawal(req);

        assertNotNull(receipt);
        assertTrue(receipt.getWithdrawalId().startsWith("WTH-BANK-"));
        assertEquals(new BigDecimal("1000.00"), receipt.getGrossAmount());
        assertEquals(new BigDecimal("1.50"), receipt.getBankingFee());
        assertEquals(new BigDecimal("998.50"), receipt.getNetAmount());
        assertEquals("PROCESSING", receipt.getStatus());
        assertNotNull(receipt.getEndToEndId());
        assertNotNull(receipt.getUetr());
    }

    @Test
    @DisplayName("Given withdrawal where fee exceeds amount or invalid IBAN, When initiateBankWithdrawal is called, Then throw IllegalArgumentException")
    void testInitiateBankWithdrawal_Validations() {
        // Amount <= fee
        InitiateBankWithdrawalRequest smallReq = InitiateBankWithdrawalRequest.builder()
                .userId(50L)
                .amount(new BigDecimal("1.00")) // fee for SEPA_INSTANT is 1.50
                .currency("EUR")
                .bankingRail(BankingRail.SEPA_INSTANT)
                .beneficiaryName("Alexander Vance")
                .beneficiaryIban("FR7630006000011234567890189")
                .beneficiaryBankName("BNP Paribas")
                .twoFactorPin("123456")
                .build();

        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateBankWithdrawal(smallReq));

        // Invalid IBAN
        InitiateBankWithdrawalRequest invalidIbanReq = InitiateBankWithdrawalRequest.builder()
                .userId(50L)
                .amount(new BigDecimal("500.00"))
                .currency("EUR")
                .bankingRail(BankingRail.SEPA)
                .beneficiaryName("Alexander Vance")
                .beneficiaryIban("INVALID-IBAN-FORMAT")
                .beneficiaryBankName("BNP Paribas")
                .twoFactorPin("123456")
                .build();

        assertThrows(IllegalArgumentException.class, () -> bankingService.initiateBankWithdrawal(invalidIbanReq));
    }

    @Test
    @DisplayName("Given valid AddBeneficiaryRequest, When addBeneficiary and getBeneficiaries are called, Then return stored beneficiary")
    void testBeneficiaries_AddAndGet() {
        AddBeneficiaryRequest req = AddBeneficiaryRequest.builder()
                .userId(99L)
                .name("Alexander Vance")
                .accountNumber("FR7630006000011234567890189")
                .bankName("BNP Paribas")
                .swiftCode("BNPAFR21XXX")
                .currency("EUR")
                .country("FR")
                .build();

        BeneficiaryResponse added = bankingService.addBeneficiary(req);
        assertNotNull(added);
        assertEquals("Alexander Vance", added.getName());
        assertEquals("ACTIVE", added.getStatus());

        List<BeneficiaryResponse> list = bankingService.getBeneficiaries(99L);
        assertNotNull(list);
        assertEquals(1, list.size());
        assertEquals(added.getId(), list.get(0).getId());
    }
}
