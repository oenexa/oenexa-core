package org.oenexa.oms.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DynamicMarketPriceResolver Unit Tests")
class DynamicMarketPriceResolverTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final DynamicMarketPriceResolver resolver =
            new DynamicMarketPriceResolver("http://localhost:8088", objectMapper);

    @Test
    @DisplayName("Given known symbol, When resolved, Then returns positive dynamic market price")
    void testResolvePrice() {
        BigDecimal btcPrice = resolver.resolvePrice("BTC-USDT");
        assertNotNull(btcPrice);
        assertTrue(btcPrice.compareTo(BigDecimal.ZERO) > 0);

        BigDecimal onxcPrice = resolver.resolvePrice("ONXC-USDT");
        assertNotNull(onxcPrice);
        assertTrue(onxcPrice.compareTo(BigDecimal.ZERO) > 0);
    }

    @Test
    @DisplayName("Given live price tick update, When updated, Then caches and returns latest price")
    void testUpdateAndCachePrice() {
        resolver.updatePrice("BTC-USDT", new BigDecimal("72500.50"));

        BigDecimal resolved = resolver.resolvePrice("BTC-USDT");
        assertEquals(0, resolved.compareTo(new BigDecimal("72500.50")));
    }

    @Test
    @DisplayName("Given unnormalized symbol, When resolved, Then normalizes and resolves correctly")
    void testNormalizeSymbol() {
        BigDecimal ethPrice = resolver.resolvePrice("ETHUSDT");
        assertNotNull(ethPrice);
        assertTrue(ethPrice.compareTo(BigDecimal.ZERO) > 0);

        BigDecimal solPrice = resolver.resolvePrice("SOL/USDT");
        assertNotNull(solPrice);
        assertTrue(solPrice.compareTo(BigDecimal.ZERO) > 0);
    }
}
