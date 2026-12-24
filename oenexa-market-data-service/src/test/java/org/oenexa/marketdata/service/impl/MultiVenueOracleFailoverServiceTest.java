package org.oenexa.marketdata.service.impl;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.marketdata.service.impl.MultiVenueOracleFailoverService.OraclePriceQuote;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("MultiVenueOracleFailoverService BDD Test Suite")
class MultiVenueOracleFailoverServiceTest {

    @Test
    @DisplayName("Given unreachable primary venue and healthy secondary venue, When resolving price, Then fails over cleanly to secondary venue")
    void givenPrimaryDownAndSecondaryUp_whenResolvingPrice_thenFailsOverToSecondary() throws Exception {
        // Given
        HttpServer secondary = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        secondary.createContext("/ticker", exchange -> {
            byte[] body = "{\"data\":[{\"lastPr\":\"69123.45\"}]}".getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, body.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(body);
            }
        });
        secondary.start();
        try {
            String primaryDead = "http://127.0.0.1:1/dead?symbol={PAIR}";
            String secondaryUp = "http://127.0.0.1:" + secondary.getAddress().getPort() + "/ticker?symbol={PAIR}";
            MultiVenueOracleFailoverService service = new MultiVenueOracleFailoverService(List.of(primaryDead, secondaryUp));

            // When
            Optional<OraclePriceQuote> quote = service.resolveLivePriceWithFailover("BTC-USDT");

            // Then
            assertTrue(quote.isPresent());
            assertEquals(0, new BigDecimal("69123.45").compareTo(quote.get().price()));
            assertEquals("127.0.0.1", quote.get().venue());
            assertTrue(service.resolveLivePriceWithFailover(" ").isEmpty());
        } finally {
            secondary.stop(0);
        }
    }
}
