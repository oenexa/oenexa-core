package org.oenexa.withdrawal.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("INT-2: EvmRpcNonceAndFeeClient Live Nonce & EIP-1559 Fee Oracle")
class EvmRpcNonceAndFeeClientTest {

    @Test
    @DisplayName("Given an EVM JSON-RPC node returning pending nonce and EIP-1559 fees, when fetching live tx params, then exact nonce and fee bounds are parsed")
    void givenLiveEvmRpcNode_whenFetchingTxParams_thenReturnsParsedNonceAndFees() throws Exception {
        ObjectMapper mapper = new ObjectMapper();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            JsonNode req = mapper.readTree(exchange.getRequestBody().readAllBytes());
            String method = req.path("method").asText();
            String resultHex = switch (method) {
                case "eth_getTransactionCount" -> "0x2a"; // 42
                case "eth_maxPriorityFeePerGas" -> "0x3b9aca00"; // 1 gwei
                case "eth_gasPrice" -> "0x2540be400"; // 10 gwei
                default -> "0x0";
            };
            byte[] resp = ("{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":\"" + resultHex + "\"}")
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
            EvmRpcNonceAndFeeClient client = new EvmRpcNonceAndFeeClient(
                    rpcUrl,
                    BigInteger.valueOf(1_500_000_000L),
                    BigInteger.valueOf(30_000_000_000L),
                    HttpClient.newHttpClient(),
                    mapper
            );

            var params = client.fetchLiveTxParams("0x7E5F4552091A69125d5DfCb7b8C2659029395Bdf");

            assertEquals(42L, params.nonce());
            assertEquals(BigInteger.valueOf(1_000_000_000L), params.maxPriorityFeePerGasWei());
            // 2 * 10 gwei + 1 gwei = 21 gwei
            assertEquals(BigInteger.valueOf(21_000_000_000L), params.maxFeePerGasWei());
        } finally {
            server.stop(0);
        }
    }
}
