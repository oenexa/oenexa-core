package org.oenexa.withdrawal.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Phase CUSTODY-2: Multi-Chain Testnet / Mainnet Raw Transaction JSON-RPC Broadcaster.
 *
 * <p>Broadcasts pre-signed raw transactions to live EVM ({@code eth_sendRawTransaction}),
 * ONXC ({@code onxc_sendRawTransaction}), and Bitcoin ({@code sendrawtransaction}) RPC nodes.
 * Remains fail-closed by default unless {@code oenexa.custody.live-broadcast-enabled=true}.</p>
 */
@Service
public class MultiChainRpcBroadcaster {

    public enum BroadcastChain {
        EVM, ONXC, BITCOIN
    }

    public record BroadcastResult(
            BroadcastChain chain,
            String txHash,
            boolean liveBroadcast,
            String rpcEndpoint
    ) {}

    private final boolean liveBroadcastEnabled;
    private final String evmRpcUrl;
    private final String onxcRpcUrl;
    private final String bitcoinRpcUrl;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;

    @Autowired
    public MultiChainRpcBroadcaster(
            @Value("${oenexa.custody.live-broadcast-enabled:${CUSTODY_LIVE_BROADCAST_ENABLED:false}}") boolean liveBroadcastEnabled,
            @Value("${oenexa.custody.rpc.evm:${CUSTODY_EVM_RPC_URL:https://rpc.sepolia.org}}") String evmRpcUrl,
            @Value("${oenexa.custody.rpc.onxc:${CHAIN_NODE_URI:http://127.0.0.1:8545}}") String onxcRpcUrl,
            @Value("${oenexa.custody.rpc.bitcoin:${CUSTODY_BTC_RPC_URL:http://127.0.0.1:18332}}") String bitcoinRpcUrl
    ) {
        this(liveBroadcastEnabled, evmRpcUrl, onxcRpcUrl, bitcoinRpcUrl,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build(), new ObjectMapper());
    }

    public MultiChainRpcBroadcaster(
            boolean liveBroadcastEnabled,
            String evmRpcUrl,
            String onxcRpcUrl,
            String bitcoinRpcUrl,
            HttpClient httpClient,
            ObjectMapper objectMapper
    ) {
        this.liveBroadcastEnabled = liveBroadcastEnabled;
        this.evmRpcUrl = evmRpcUrl;
        this.onxcRpcUrl = onxcRpcUrl;
        this.bitcoinRpcUrl = bitcoinRpcUrl;
        this.httpClient = httpClient;
        this.objectMapper = objectMapper;
    }

    public BroadcastResult broadcastSignedTransaction(BroadcastChain chain, String signedRawTxHex) {
        if (chain == null || signedRawTxHex == null || signedRawTxHex.isBlank()) {
            throw new IllegalArgumentException("chain and signedRawTxHex are required");
        }
        if (!liveBroadcastEnabled) {
            throw new IllegalStateException(
                    "Live custody transaction broadcast is fail-closed. Set CUSTODY_LIVE_BROADCAST_ENABLED=true to broadcast to " + chain
            );
        }

        String rpcUrl = switch (chain) {
            case EVM -> evmRpcUrl;
            case ONXC -> onxcRpcUrl;
            case BITCOIN -> bitcoinRpcUrl;
        };
        String method = switch (chain) {
            case EVM -> "eth_sendRawTransaction";
            case ONXC -> "onxc_sendRawTransaction";
            case BITCOIN -> "sendrawtransaction";
        };

        try {
            Map<String, Object> payload = Map.of(
                    "jsonrpc", "2.0",
                    "id", 1,
                    "method", method,
                    "params", List.of(signedRawTxHex.trim())
            );
            String json = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(rpcUrl))
                    .timeout(Duration.ofSeconds(8))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200 || response.body() == null || response.body().isBlank()) {
                throw new IllegalStateException("RPC broadcast failed with HTTP status " + response.statusCode());
            }
            JsonNode root = objectMapper.readTree(response.body());
            if (root.hasNonNull("error")) {
                throw new IllegalStateException("RPC node rejected transaction: " + root.get("error").toString());
            }
            String txHash = root.path("result").asText("");
            if (txHash.isBlank()) {
                throw new IllegalStateException("RPC node returned empty transaction hash");
            }
            return new BroadcastResult(chain, txHash, true, rpcUrl);
        } catch (IllegalStateException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to broadcast signed transaction to " + chain + ": " + ex.getMessage(), ex);
        }
    }
}
