package org.oenexa.banking.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.banking.dto.request.AddBeneficiaryRequest;
import org.oenexa.banking.dto.request.ConfirmBankDepositRequest;
import org.oenexa.banking.dto.request.InitiateBankWithdrawalRequest;
import org.oenexa.banking.dto.request.InitiateTransferRequest;
import org.oenexa.banking.dto.response.*;
import org.oenexa.banking.entity.BankingRail;
import org.oenexa.banking.entity.TransferEntity;
import org.oenexa.banking.repository.fake.InMemoryBankLedgerRepository;
import org.oenexa.banking.repository.fake.InMemoryBeneficiaryRepository;
import org.oenexa.banking.repository.fake.InMemoryTransferRepository;
import org.oenexa.banking.service.BankingService;
import org.oenexa.banking.service.impl.BankingServiceImpl;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BankingController BDD Test Suite - Zero Mockito")
class BankingControllerTest {

    private static BankingController createController() {
        BankingService bankingService = new BankingServiceImpl(
                new InMemoryBeneficiaryRepository(),
                new InMemoryTransferRepository(),
                new InMemoryBankLedgerRepository()
        );
        return new BankingController(bankingService);
    }

    @Test
    @DisplayName("Given valid transfer request DTO, When transfer endpoint is called, Then return 201 CREATED with ApiResponse envelope")
    void testTransferEndpoint_Success() {
        // Given
        BankingController controller = createController();
        InitiateTransferRequest request = InitiateTransferRequest.builder()
                .userId(1L)
                .bankAccountId(2L)
                .beneficiaryId(3L)
                .amount(new BigDecimal("100.00"))
                .currency("GBP")
                .direction(TransferEntity.TransferDirection.OUTBOUND)
                .reference("REF-1")
                .build();

        // When
        ResponseEntity<ApiResponse<TransferResponse>> response = controller.transfer(request);

        // Then
        assertNotNull(response);
        assertEquals(201, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());
        assertEquals("Transfer initiated successfully", response.getBody().getMessage());

        TransferResponse data = response.getBody().getData();
        assertNotNull(data);
        assertEquals(1L, data.getUserId());
        assertEquals(new BigDecimal("100.00"), data.getAmount());
    }

    @Test
    @DisplayName("Given valid IBAN query param, When validateIban is called, Then return 200 OK with validation DTO")
    void testValidateIbanEndpoint_Valid() {
        // Given
        BankingController controller = createController();

        // When
        ResponseEntity<ApiResponse<IbanValidationResponse>> response = controller.validateIban("GB82WEST12345698765432");

        // Then
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());

        IbanValidationResponse data = response.getBody().getData();
        assertNotNull(data);
        assertTrue(data.isValid());
        assertEquals("GB", data.getCountryCode());
    }

    @Test
    @DisplayName("Given currency and rail, When getDepositInstructions endpoint is called, Then return 200 OK with virtual account details")
    void testGetDepositInstructionsEndpoint() {
        // Given
        BankingController controller = createController();

        // When
        ResponseEntity<ApiResponse<BankDepositInstructionsDto>> response =
                controller.getDepositInstructions(10L, "EUR", BankingRail.SEPA_INSTANT);

        // Then
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        BankDepositInstructionsDto data = response.getBody().getData();
        assertNotNull(data);
        assertEquals("EUR", data.getCurrency());
        assertEquals("BNPAFR21XXX", data.getBicSwift());
        assertEquals("ONXC-EUR-10", data.getPaymentReference());
    }

    @Test
    @DisplayName("Given ConfirmBankDepositRequest, When confirmDeposit is called, Then return 201 CREATED with deposit receipt")
    void testConfirmDepositEndpoint() {
        // Given
        BankingController controller = createController();
        ConfirmBankDepositRequest request = ConfirmBankDepositRequest.builder()
                .userId(10L)
                .amount(new BigDecimal("2500.00"))
                .currency("EUR")
                .bankingRail(BankingRail.SEPA_INSTANT)
                .paymentReference("ONXC-EUR-10")
                .senderLegalName("Claire Moreau")
                .build();

        // When
        ResponseEntity<ApiResponse<BankDepositReceiptDto>> response = controller.confirmDeposit(request);

        // Then
        assertNotNull(response);
        assertEquals(201, response.getStatusCode().value());
        assertNotNull(response.getBody());
        BankDepositReceiptDto data = response.getBody().getData();
        assertNotNull(data);
        assertEquals("CONFIRMED", data.getStatus());
        assertEquals(new BigDecimal("2500.00"), data.getAmount());
    }

    @Test
    @DisplayName("Given InitiateBankWithdrawalRequest, When initiateWithdrawal is called, Then return 201 CREATED with withdrawal receipt")
    void testInitiateWithdrawalEndpoint() {
        // Given
        BankingController controller = createController();
        InitiateBankWithdrawalRequest request = InitiateBankWithdrawalRequest.builder()
                .userId(10L)
                .amount(new BigDecimal("500.00"))
                .currency("EUR")
                .bankingRail(BankingRail.SEPA_INSTANT)
                .beneficiaryName("Claire Moreau")
                .beneficiaryIban("FR7630006000011234567890189")
                .beneficiaryBankName("BNP Paribas")
                .twoFactorPin("123456")
                .build();

        // When
        ResponseEntity<ApiResponse<BankWithdrawalReceiptDto>> response = controller.initiateWithdrawal(request);

        // Then
        assertNotNull(response);
        assertEquals(201, response.getStatusCode().value());
        assertNotNull(response.getBody());
        BankWithdrawalReceiptDto data = response.getBody().getData();
        assertNotNull(data);
        assertEquals("PROCESSING", data.getStatus());
        assertEquals(new BigDecimal("500.00"), data.getGrossAmount());
        assertEquals(new BigDecimal("1.50"), data.getBankingFee());
        assertEquals(new BigDecimal("498.50"), data.getNetAmount());
    }

    @Test
    @DisplayName("Given AddBeneficiaryRequest, When addBeneficiary and getBeneficiaries are called, Then return 201 and 200 OK")
    void testBeneficiaryEndpoints() {
        // Given
        BankingController controller = createController();
        AddBeneficiaryRequest req = AddBeneficiaryRequest.builder()
                .userId(77L)
                .name("Claire Moreau")
                .accountNumber("GB82WEST12345698765432")
                .bankName("NatWest")
                .build();

        // When
        ResponseEntity<ApiResponse<BeneficiaryResponse>> addRes = controller.addBeneficiary(req);
        ResponseEntity<ApiResponse<List<BeneficiaryResponse>>> listRes = controller.getBeneficiaries(77L);

        // Then
        assertNotNull(addRes);
        assertEquals(201, addRes.getStatusCode().value());
        assertNotNull(listRes);
        assertEquals(200, listRes.getStatusCode().value());
        assertEquals(1, listRes.getBody().getData().size());
    }
}
