package org.oenexa.banking.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.banking.entity.TransferEntity;
import org.oenexa.banking.service.BankingService;
import org.oenexa.banking.service.impl.BankingServiceImpl;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("BankingController BDD Test Suite")
class BankingControllerTest {

    @Test
    @DisplayName("Given valid transfer request parameters, When transfer endpoint is called, Then delegate to BankingService and return 200 OK")
    void testTransfer() {
        // Given: Real BankingServiceImpl instance (zero mocks, zero stubs)
        BankingService bankingService = new BankingServiceImpl();
        BankingController controller = new BankingController(bankingService);

        // When
        ResponseEntity<TransferEntity> response = controller.transfer(1L, 2L, 3L, new BigDecimal("100.00"), "GBP", TransferEntity.TransferDirection.OUTBOUND, "REF-1");

        // Then
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertNotNull(response.getBody());
        assertEquals(1L, response.getBody().getUserId());
        assertEquals(2L, response.getBody().getBankAccountId());
        assertEquals(3L, response.getBody().getBeneficiaryId());
        assertEquals(new BigDecimal("100.00"), response.getBody().getAmount());
        assertEquals("GBP", response.getBody().getCurrency());
        assertEquals(TransferEntity.TransferDirection.OUTBOUND, response.getBody().getDirection());
        assertEquals("REF-1", response.getBody().getReference());
    }

    @Test
    @DisplayName("Given valid IBAN string, When validateIban endpoint is called, Then delegate to BankingService and return true")
    void testValidateIban() {
        // Given: Real BankingServiceImpl instance (zero mocks, zero stubs)
        BankingService bankingService = new BankingServiceImpl();
        BankingController controller = new BankingController(bankingService);

        // When
        ResponseEntity<Boolean> response = controller.validateIban("GB82WEST12345698765432");

        // Then
        assertNotNull(response);
        assertEquals(200, response.getStatusCode().value());
        assertEquals(Boolean.TRUE, response.getBody());
    }
}
