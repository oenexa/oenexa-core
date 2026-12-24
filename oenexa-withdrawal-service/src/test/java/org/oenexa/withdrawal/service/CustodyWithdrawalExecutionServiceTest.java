package org.oenexa.withdrawal.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.security.custody.CustodyKeyVaultSpi.SealedSeedEnvelope;
import org.oenexa.security.custody.MlKemCustodyKeyVault;

import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("INT-1: CustodyWithdrawalExecutionService Real Signing & Live JSON-RPC Broadcast")
class CustodyWithdrawalExecutionServiceTest {

    private static final byte[] TEST_SEED = HexFormat.of().parseHex(
            "000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f");

    @Test
    @DisplayName("Given liveBroadcastEnabled=false, when executing ETH withdrawal, then real EIP-1559 tx is signed without broadcasting")
    void givenDryRunMode_whenExecutingEthWithdrawal_thenSignsRealEip1559WithoutRpcBroadcast() {
        MlKemCustodyKeyVault vault = new MlKemCustodyKeyVault();
        vault.registerKey("test-key");
        SealedSeedEnvelope envelope = vault.sealMasterSeed("test-key", TEST_SEED);

        MultiChainRpcBroadcaster broadcaster = new MultiChainRpcBroadcaster(
                false, "http://127.0.0.1:1", "http://127.0.0.1:1", "http://127.0.0.1:1",
                HttpClient.newHttpClient(), new ObjectMapper());

        CustodyWithdrawalExecutionService service = new CustodyWithdrawalExecutionService(
                vault, envelope, broadcaster, false, 11155111L,
                BigInteger.valueOf(1_500_000_000L), BigInteger.valueOf(30_000_000_000L), 21_000L, 0);

        var result = service.executeWithdrawal(
                "ETHEREUM",
                "0x7E5F4552091A69125d5DfCb7b8C2659029395Bdf",
                new BigDecimal("0.05000000")
        );

        assertFalse(result.liveBroadcast());
        assertTrue(result.fromAddress().startsWith("0x"));
        assertTrue(result.signedRawTxHex().startsWith("0x02"));
        assertTrue(result.txHash().startsWith("0x"));
        assertEquals(66, result.txHash().length());
    }

    @Test
    @DisplayName("Given liveBroadcastEnabled=true and a local Sepolia JSON-RPC server, when executing ETH withdrawal, then signed EIP-1559 raw tx is broadcasted via eth_sendRawTransaction")
    void givenLiveMode_whenExecutingEthWithdrawal_thenBroadcastsSignedEip1559ToRpc() throws Exception {
        AtomicReference<String> capturedRpcBody = new AtomicReference<>();
        String expectedRpcTxHash = "0xaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] reqBytes = exchange.getRequestBody().readAllBytes();
            capturedRpcBody.set(new String(reqBytes, StandardCharsets.UTF_8));
            byte[] resp = ("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":\"" + expectedRpcTxHash + "\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();
        try {
            String rpcUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            MlKemCustodyKeyVault vault = new MlKemCustodyKeyVault();
            vault.registerKey("live-sepolia-key");
            SealedSeedEnvelope envelope = vault.sealMasterSeed("live-sepolia-key", TEST_SEED);

            MultiChainRpcBroadcaster broadcaster = new MultiChainRpcBroadcaster(
                    true, rpcUrl, rpcUrl, rpcUrl, HttpClient.newHttpClient(), new ObjectMapper());

            CustodyWithdrawalExecutionService service = new CustodyWithdrawalExecutionService(
                    vault, envelope, broadcaster, true, 11155111L,
                    BigInteger.valueOf(1_500_000_000L), BigInteger.valueOf(30_000_000_000L), 21_000L, 0);

            var result = service.executeWithdrawal(
                    "SEPOLIA",
                    "0x7E5F4552091A69125d5DfCb7b8C2659029395Bdf",
                    new BigDecimal("0.01000000")
            );

            assertTrue(result.liveBroadcast());
            assertEquals(expectedRpcTxHash, result.txHash());
            assertTrue(result.signedRawTxHex().startsWith("0x02"));
            assertNotNull(capturedRpcBody.get());
            assertTrue(capturedRpcBody.get().contains("eth_sendRawTransaction"));
            assertTrue(capturedRpcBody.get().contains(result.signedRawTxHex()));
        } finally {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("Given liveBroadcastEnabled=true and a local Bitcoin JSON-RPC server, when executing BTC withdrawal, then signed SegWit v0 raw tx is broadcasted via sendrawtransaction")
    void givenLiveMode_whenExecutingBitcoinWithdrawal_thenBroadcastsSignedSegWitToRpc() throws Exception {
        AtomicReference<String> capturedRpcBody = new AtomicReference<>();
        String expectedBtcTxid = "bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            capturedRpcBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] resp = ("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":\"" + expectedBtcTxid + "\"}")
                    .getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, resp.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(resp);
            }
        });
        server.start();
        try {
            String rpcUrl = "http://127.0.0.1:" + server.getAddress().getPort();
            MlKemCustodyKeyVault vault = new MlKemCustodyKeyVault();
            vault.registerKey("live-btc-key");
            SealedSeedEnvelope envelope = vault.sealMasterSeed("live-btc-key", TEST_SEED);

            MultiChainRpcBroadcaster broadcaster = new MultiChainRpcBroadcaster(
                    true, rpcUrl, rpcUrl, rpcUrl, HttpClient.newHttpClient(), new ObjectMapper());

            CustodyWithdrawalExecutionService service = new CustodyWithdrawalExecutionService(
                    vault, envelope, broadcaster, true, 11155111L,
                    BigInteger.valueOf(1_500_000_000L), BigInteger.valueOf(30_000_000_000L), 21_000L, 0);

            var result = service.executeWithdrawal(
                    "BITCOIN",
                    "tb1qw508d6qejxtdg4y5r3zarvary0c5xw7kxpjzsx",
                    new BigDecimal("0.00100000")
            );

            assertTrue(result.liveBroadcast());
            assertEquals(expectedBtcTxid, result.txHash());
            assertTrue(result.fromAddress().startsWith("tb1q"));
            assertTrue(result.signedRawTxHex().startsWith("020000000001"));
            assertTrue(capturedRpcBody.get().contains("sendrawtransaction"));
            assertTrue(capturedRpcBody.get().contains(result.signedRawTxHex()));
        } finally {
            server.stop(0);
        }
    }
}
