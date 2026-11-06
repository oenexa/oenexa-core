package org.oenexa.wallet.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ErrorResponse;
import org.oenexa.common.exception.DuplicateResourceException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("GlobalWalletExceptionHandler Unit Test Suite")
class GlobalWalletExceptionHandlerTest {

    private final GlobalWalletExceptionHandler handler = new GlobalWalletExceptionHandler();

    @Test
    @DisplayName("Given ResourceNotFoundException, When handled, Then returns HTTP 404 with ErrorResponse")
    void testHandleResourceNotFound() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/wallets/id/99");

        ResourceNotFoundException ex = new ResourceNotFoundException("Wallet", "id", 99L);
        ResponseEntity<ErrorResponse> response = handler.handleResourceNotFound(ex, request);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(404, response.getBody().getStatus());
        assertTrue(response.getBody().getMessage().contains("Wallet"));
        assertEquals("/api/v1/wallets/id/99", response.getBody().getPath());
    }

    @Test
    @DisplayName("Given DuplicateResourceException, When handled, Then returns HTTP 409 with ErrorResponse")
    void testHandleDuplicateResource() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/wallets");

        DuplicateResourceException ex = new DuplicateResourceException("Wallet already exists");
        ResponseEntity<ErrorResponse> response = handler.handleDuplicateResource(ex, request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(409, response.getBody().getStatus());
        assertEquals("Wallet already exists", response.getBody().getMessage());
    }

    @Test
    @DisplayName("Given InsufficientBalanceException, When handled, Then returns HTTP 400 with ErrorResponse")
    void testHandleInsufficientBalance() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/wallets/withdraw");

        InsufficientBalanceException ex = new InsufficientBalanceException("Insufficient balance");
        ResponseEntity<ErrorResponse> response = handler.handleInsufficientBalance(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(400, response.getBody().getStatus());
        assertEquals("Insufficient balance", response.getBody().getMessage());
    }

    @Test
    @DisplayName("Given MethodArgumentNotValidException, When handled, Then returns HTTP 400 with validation errors")
    void testHandleValidation() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/wallets");

        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "target");
        bindingResult.addError(new FieldError("target", "currency", null, false, null, null, "Currency is required"));

        MethodParameter parameter = new MethodParameter(
                this.getClass().getDeclaredMethod("testHandleValidation"), -1);
        MethodArgumentNotValidException ex = new MethodArgumentNotValidException(parameter, bindingResult);

        ResponseEntity<ErrorResponse> response = handler.handleValidation(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(400, response.getBody().getStatus());
        assertEquals("Validation failed", response.getBody().getMessage());
        assertNotNull(response.getBody().getErrors());
        assertFalse(response.getBody().getErrors().isEmpty());
        assertEquals("currency", response.getBody().getErrors().get(0).getField());
    }

    @Test
    @DisplayName("Given IllegalArgumentException, When handled, Then returns HTTP 400 with ErrorResponse")
    void testHandleIllegalArgument() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/wallets");

        IllegalArgumentException ex = new IllegalArgumentException("Illegal argument provided");
        ResponseEntity<ErrorResponse> response = handler.handleIllegalArgument(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(400, response.getBody().getStatus());
        assertEquals("Illegal argument provided", response.getBody().getMessage());
    }

    @Test
    @DisplayName("Given BusinessException, When handled, Then returns HTTP 400 with ErrorResponse")
    void testHandleBusinessException() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRequestURI("/api/v1/wallets/withdraw");

        org.oenexa.common.exception.BusinessException ex = new org.oenexa.common.exception.BusinessException("Invalid destination address");
        ResponseEntity<ErrorResponse> response = handler.handleBusinessException(ex, request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(400, response.getBody().getStatus());
        assertEquals("Invalid destination address", response.getBody().getMessage());
    }
}