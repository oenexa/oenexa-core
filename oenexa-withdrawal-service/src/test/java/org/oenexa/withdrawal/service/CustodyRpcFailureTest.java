package org.oenexa.withdrawal.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.oenexa.withdrawal.service.MultiChainRpcBroadcaster.BroadcastChain.EVM;

class CustodyRpcFailureTest {
    private static final String FROM = "0x" + "1".repeat(40);

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {" ", "{", "{}", "{\"error\":{\"code\":-32000}}"})
    @DisplayName("Given an unavailable or invalid loopback response, When custody requests a nonce or broadcasts, Then both fail")
    void deniesMissingResults(String body) throws Exception {
        // Given
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                byte[] bytes = (body == null ? "{}" : body).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(body == null ? 503 : 200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort();
            var client = new EvmRpcNonceAndFeeClient(url, BigInteger.ONE, BigInteger.TEN);
            var broadcaster = new MultiChainRpcBroadcaster(true, url, url, url);

            // When
            var nonce = assertThrows(IllegalStateException.class, () -> client.fetchLiveTxParams(FROM));
            var broadcast = assertThrows(IllegalStateException.class, () -> broadcaster.broadcastSignedTransaction(EVM, "0x02"));

            // Then
            assertTrue(nonce.getMessage().contains("eth_getTransactionCount"));
            assertTrue(broadcast.getMessage().contains("RPC") || broadcast.getMessage().contains("broadcast"));
        } finally {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("Given no priority quote and zero gas price, When fees are requested, Then configured defaults protect the transaction")
    void handlesMissingFees() throws Exception {
        // Given
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var calls = new AtomicInteger();
        server.createContext("/", exchange -> {
            try (exchange) {
                String body = calls.incrementAndGet() == 2 ? "{}" : "{\"result\":\"0x0\"}";
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
        try {
            var client = new EvmRpcNonceAndFeeClient("http://127.0.0.1:" + server.getAddress().getPort(),
                    BigInteger.ONE, BigInteger.TEN);

            // When
            var params = client.fetchLiveTxParams(FROM);

            // Then
            assertEquals(0, params.nonce());
            assertEquals(BigInteger.ONE, params.maxPriorityFeePerGasWei());
            assertEquals(BigInteger.TEN, params.maxFeePerGasWei());
        } finally {
            server.stop(0);
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "1", "0x", "0x-1", "0x+1", "0x01", "0xZZ"})
    @DisplayName("Given an invalid RPC quantity, When parsed for signing, Then it is rejected")
    void rejectsMalformedQuantities(String input) {
        // Given
        String overflow = "0x1" + "0".repeat(64);
        // When
        var denied = assertThrows(IllegalArgumentException.class, () -> EvmRpcNonceAndFeeClient.parseHexQuantity(input));
        // Then
        assertTrue(denied.getMessage().contains("quantity"));
        assertThrows(IllegalArgumentException.class, () -> EvmRpcNonceAndFeeClient.parseHexQuantity(overflow));
    }

    @Test
    @DisplayName("Given a missing sender, When requesting a nonce, Then validation fails before RPC")
    void requiresSender() {
        // Given
        var client = new EvmRpcNonceAndFeeClient("http://127.0.0.1:1", BigInteger.ONE, BigInteger.TEN);
        // When
        var missing = assertThrows(IllegalArgumentException.class, () -> client.fetchLiveTxParams(null));
        var blank = assertThrows(IllegalArgumentException.class, () -> client.fetchLiveTxParams(" "));
        // Then
        assertEquals(missing.getMessage(), blank.getMessage());
    }
}
