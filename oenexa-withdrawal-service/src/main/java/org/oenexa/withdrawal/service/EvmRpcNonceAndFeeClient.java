package org.oenexa.withdrawal.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Phase INT-2: Live EVM JSON-RPC Nonce & EIP-1559 Fee Oracle Client.
 *
 * <p>Queries {@code eth_getTransactionCount} ("pending"), {@code eth_maxPriorityFeePerGas},
 * and {@code eth_gasPrice} so live Sepolia / Mainnet EIP-1559 transactions use real on-chain
 * nonces and dynamic gas bounds.</p>
 */
@Service
public class EvmRpcNonceAndFeeClient {
    // EIP-1474 quantities are unsigned, minimally encoded and bounded here to uint256.
    private static final Pattern QUANTITY = Pattern.compile("0x(?:0|[1-9a-fA-F][0-9a-fA-F]{0,63})");

    public record EvmTxParams(
            long nonce,
            BigInteger maxPriorityFeePerGasWei,
            BigInteger maxFeePerGasWei
    ) {}

    private final String evmRpcUrl;
    private final BigInteger fallbackPriorityFeeWei;
    private final BigInteger fallbackMaxFeeWei;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public EvmRpcNonceAndFeeClient(
            @Value("${oenexa.custody.rpc.evm:${CUSTODY_EVM_RPC_URL:https://rpc.sepolia.org}}") String evmRpcUrl,
            @Value("${oenexa.custody.evm.max-priority-fee-wei:${CUSTODY_EVM_PRIORITY_FEE_WEI:1500000000}}") BigInteger fallbackPriorityFeeWei,
            @Value("${oenexa.custody.evm.max-fee-wei:${CUSTODY_EVM_MAX_FEE_WEI:30000000000}}") BigInteger fallbackMaxFeeWei
    ) {
        this(evmRpcUrl, fallbackPriorityFeeWei, fallbackMaxFeeWei,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build(), new ObjectMapper());
    }

    public EvmRpcNonceAndFeeClient(
            String evmRpcUrl,
            BigInteger fallbackPriorityFeeWei,
            BigInteger fallbackMaxFeeWei,
            HttpClient httpClient,
            ObjectMapper objectMapper
    ) {
        this.evmRpcUrl = evmRpcUrl;
        this.fallbackPriorityFeeWei = fallbackPriorityFeeWei;
        this.fallbackMaxFeeWei = fallbackMaxFeeWei;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    /**
     * Fetches the live pending nonce and EIP-1559 fee suggestions from the configured EVM JSON-RPC endpoint.
     */
    public EvmTxParams fetchLiveTxParams(String fromAddress) {
        if (fromAddress == null || fromAddress.isBlank()) {
            throw new IllegalArgumentException("fromAddress is required");
        }
        long nonce = parseHexQuantity(callRpc("eth_getTransactionCount", List.of(fromAddress, "pending"))).longValueExact();
        BigInteger priorityFee = queryOptionalHex("eth_maxPriorityFeePerGas", fallbackPriorityFeeWei);
        BigInteger gasPrice = queryOptionalHex("eth_gasPrice", fallbackMaxFeeWei);
        // EIP-1559 safety headroom: maxFee = max(2 * gasPrice + priorityFee, fallbackMaxFeeWei if gasPrice == 0)
        BigInteger maxFee = gasPrice.multiply(BigInteger.TWO).add(priorityFee);
        if (gasPrice.signum() == 0) {
            maxFee = fallbackMaxFeeWei.max(priorityFee);
        }
        return new EvmTxParams(nonce, priorityFee, maxFee);
    }

    private BigInteger queryOptionalHex(String method, BigInteger fallback) {
        try {
            String hex = callRpc(method, List.of());
            return parseHexQuantity(hex);
        } catch (RuntimeException ex) {
            return fallback;
        }
    }

    private String callRpc(String method, List<Object> params) {
        try {
            Map<String, Object> body = Map.of(
                    "jsonrpc", "2.0",
                    "id", 1,
                    "method", method,
                    "params", params
            );
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(evmRpcUrl))
                    .timeout(Duration.ofSeconds(6))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 || response.body() == null || response.body().isBlank()) {
                throw new IllegalStateException("EVM RPC " + method + " failed with HTTP " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            if (root.hasNonNull("error")) {
                throw new IllegalStateException("EVM RPC " + method + " error: " + root.get("error"));
            }
            String result = root.path("result").asText("");
            if (result.isBlank()) {
                throw new IllegalStateException("EVM RPC " + method + " returned empty result");
            }
            return result;
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("EVM RPC " + method + " call failed: " + ex.getMessage(), ex);
        }
    }

    static BigInteger parseHexQuantity(String hex) {
        if (hex == null || !QUANTITY.matcher(hex).matches()) {
            throw new IllegalArgumentException("Expected a canonical unsigned EVM quantity");
        }
        return new BigInteger(hex.substring(2), 16);
    }
}
