package org.oenexa.gateway.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.cors.reactive.CorsWebFilter;

import static org.junit.jupiter.api.Assertions.assertNotNull;

@DisplayName("GatewayConfig BDD Test Suite")
class GatewayConfigTest {

    @Test
    @DisplayName("Given configured allowed origins, When corsWebFilter is created, Then initializes reactive CORS filter")
    void testCorsWebFilterBean() {
        // Given
        GatewayConfig config = new GatewayConfig();

        // When
        CorsWebFilter filter = config.corsWebFilter("https://app.oenexa.com, , http://localhost:3000");

        // Then
        assertNotNull(filter);
    }
}
