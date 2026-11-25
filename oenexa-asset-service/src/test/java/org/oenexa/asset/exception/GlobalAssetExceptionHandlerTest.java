package org.oenexa.asset.exception;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class GlobalAssetExceptionHandlerTest {

    private final GlobalAssetExceptionHandler handler = new GlobalAssetExceptionHandler();

    @Test
    @DisplayName("Handle AssetNotFoundException returns 404")
    void testAssetNotFound() {
        ResponseEntity<Map<String, Object>> response = handler.handleAssetNotFound(new AssetNotFoundException("BTC not found"));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("BTC not found", response.getBody().get("message"));
    }

    @Test
    @DisplayName("Handle NetworkNotFoundException returns 404")
    void testNetworkNotFound() {
        ResponseEntity<Map<String, Object>> response = handler.handleNetworkNotFound(new NetworkNotFoundException("Network TRON not found"));
        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertEquals("Network TRON not found", response.getBody().get("message"));
    }

    @Test
    @DisplayName("Handle DuplicateAssetException returns 409")
    void testDuplicateAsset() {
        ResponseEntity<Map<String, Object>> response = handler.handleDuplicateAsset(new DuplicateAssetException("Asset BTC already exists"));
        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertEquals("Asset BTC already exists", response.getBody().get("message"));
    }

    @Test
    @DisplayName("Handle InvalidAssetOperationException returns 400")
    void testInvalidOperation() {
        ResponseEntity<Map<String, Object>> response = handler.handleInvalidOperation(new InvalidAssetOperationException("Deposit disabled"));
        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertEquals("Deposit disabled", response.getBody().get("message"));
    }

    @Test
    @DisplayName("Handle AccessDeniedException returns 403")
    void testAccessDenied() {
        ResponseEntity<Map<String, Object>> response = handler.handleAccessDenied(new AccessDeniedException("Forbidden"));
        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertEquals("Forbidden", response.getBody().get("message"));
    }

    @Test
    @DisplayName("Handle Generic Exception returns 500")
    void testGenericException() {
        ResponseEntity<Map<String, Object>> response = handler.handleGenericException(new RuntimeException("DB crash"));
        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertTrue(response.getBody().get("message").toString().contains("DB crash"));
    }
}
