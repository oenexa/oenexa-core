package org.oenexa.banking.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.banking.dto.request.InitiateTransferRequest;
import org.oenexa.banking.dto.response.IbanValidationResponse;
import org.oenexa.banking.dto.response.TransferResponse;
import org.oenexa.banking.entity.TransferEntity;
import org.oenexa.banking.service.BankingService;
import org.oenexa.banking.service.impl.BankingServiceImpl;
import org.oenexa.common.dto.ApiResponse;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BankingController BDD Test Suite - Zero Mockito")
class BankingControllerTest {

    @Test
    @DisplayName("Given valid transfer request DTO, When transfer endpoint is called, Then return 201 CREATED with ApiResponse envelope")
    void testTransferEndpoint_Success() {
        // Given: Real BankingServiceImpl instance (Zero Mockito policy)
        BankingService bankingService = new BankingServiceImpl();
        BankingController controller = new BankingController(bankingService);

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
        assertEquals(2L, data.getBankAccountId());
        assertEquals(3L, data.getBeneficiaryId());
        assertEquals(new BigDecimal("100.00"), data.getAmount());
        assertEquals("GBP", data.getCurrency());
        assertEquals(TransferEntity.TransferDirection.OUTBOUND, data.getDirection());
        assertEquals(TransferEntity.TransferStatus.PENDING, data.getStatus());
        assertEquals("REF-1", data.getReference());
        assertNotNull(data.getUuid());
        assertNotNull(data.getCreatedAt());
        assertNotNull(data.getUpdatedAt());
    }

    @Test
    @DisplayName("Given valid IBAN string, When validateIban endpoint is called, Then return 200 OK with valid result")
    void testValidateIbanEndpoint_Valid() {
        // Given
        BankingService bankingService = new BankingServiceImpl();
        BankingController controller = new BankingController(bankingService);

        // When
        ResponseEntity<ApiResponse<IbanValidationResponse>> response =
                controller.validateIban("GB82WEST12345698765432");

        // Then
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());

        IbanValidationResponse data = response.getBody().getData();
        assertNotNull(data);
        assertTrue(data.isValid());
        assertEquals("GB", data.getCountryCode());
        assertEquals("GB82WEST12345698765432", data.getIban());
    }

    @Test
    @DisplayName("Given invalid IBAN string, When validateIban endpoint is called, Then return 200 OK with valid=false")
    void testValidateIbanEndpoint_Invalid() {
        // Given
        BankingService bankingService = new BankingServiceImpl();
        BankingController controller = new BankingController(bankingService);

        // When
        ResponseEntity<ApiResponse<IbanValidationResponse>> response =
                controller.validateIban("INVALID_IBAN_123");

        // Then
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isSuccess());

        IbanValidationResponse data = response.getBody().getData();
        assertNotNull(data);
        assertFalse(data.isValid());
    }
}
