package org.oenexa.ledger.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.common.dto.ApiResponse;
import org.oenexa.common.exception.BusinessException;
import org.oenexa.common.exception.InsufficientBalanceException;
import org.oenexa.common.exception.ResourceNotFoundException;
import org.oenexa.ledger.controller.LedgerController;
import org.springframework.core.MethodParameter;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("GlobalLedgerExceptionHandler BDD Test Suite")
class GlobalLedgerExceptionHandlerTest {

    @Test
    @DisplayName("Given domain, validation, and system exceptions, When handled, Then map exact HTTP status codes")
    void testAllExceptionHandlers() throws Exception {
        // Given
        GlobalLedgerExceptionHandler handler = new GlobalLedgerExceptionHandler();
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "req");
        bindingResult.addError(new FieldError("req", "amount", "must be positive"));
        Method method = LedgerController.class.getMethod("getJournals", String.class, String.class);
        MethodParameter param = new MethodParameter(method, 0);
        MethodArgumentNotValidException validationEx = new MethodArgumentNotValidException(param, bindingResult);

        // When
        ResponseEntity<ApiResponse<Void>> insufficient = handler.handleInsufficientBalance(new InsufficientBalanceException("No funds"));
        ResponseEntity<ApiResponse<Void>> notFound = handler.handleResourceNotFound(new ResourceNotFoundException("Account", "id", "1"));
        ResponseEntity<ApiResponse<Void>> business = handler.handleBusinessException(new BusinessException("Bad rule"));
        ResponseEntity<ApiResponse<Void>> validation = handler.handleValidationException(validationEx);
        ResponseEntity<ApiResponse<Void>> generic = handler.handleGenericException(new RuntimeException("DB offline"));

        // Then
        assertEquals(422, insufficient.getStatusCode().value());
        assertEquals(404, notFound.getStatusCode().value());
        assertEquals(400, business.getStatusCode().value());
        assertEquals(400, validation.getStatusCode().value());
        assertTrue(validation.getBody().getMessage().contains("amount: must be positive"));
        assertEquals(500, generic.getStatusCode().value());
    }
}
