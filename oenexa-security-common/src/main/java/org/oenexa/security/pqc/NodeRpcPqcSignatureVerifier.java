package org.oenexa.security.pqc;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.node.BooleanNode;
import com.fasterxml.jackson.databind.node.IntNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Objects;

/**
 * Requires local ML-DSA-65 verification and independent confirmation from the ONXC node.
 * Calls {@code onxc_verifyWalletBindingSignature} on the configured {@code oenexa-node} JSON-RPC endpoint
 * and fails closed on any transport, HTTP, JSON-RPC, or signature error.
 */
public class NodeRpcPqcSignatureVerifier implements PqcWalletBindingChallengeService.PqcSignatureVerifier {

    private static final Logger log = LoggerFactory.getLogger(NodeRpcPqcSignatureVerifier.class);
    private static final int REQUEST_ID = 1;
    private static final int MAX_RESPONSE_BYTES = 4096;
    private static final String RPC_VERSION = "2.0";
    private final MlDsa65WalletSignatureVerifier local = new MlDsa65WalletSignatureVerifier();
    private final URI nodeRpcUri;
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final Duration requestTimeout;

    public NodeRpcPqcSignatureVerifier(String nodeRpcUrl) {
        this(nodeRpcUrl, HybridTlsClient.create(), new ObjectMapper(), Duration.ofSeconds(5));
    }

    public NodeRpcPqcSignatureVerifier(String nodeRpcUrl, HttpClient httpClient, ObjectMapper objectMapper, Duration requestTimeout) {
        if (nodeRpcUrl == null || nodeRpcUrl.isBlank()) {
            throw new IllegalArgumentException("nodeRpcUrl is required");
        }
        this.nodeRpcUri = URI.create(nodeRpcUrl.trim());
        boolean localHttp = "http".equalsIgnoreCase(nodeRpcUri.getScheme())
                && "127.0.0.1".equals(nodeRpcUri.getHost());
        if (nodeRpcUri.getHost() == null || nodeRpcUri.getUserInfo() != null
                || (!"https".equalsIgnoreCase(nodeRpcUri.getScheme()) && !localHttp)) {
            throw new IllegalArgumentException("Wallet verification requires HTTPS or HTTP on 127.0.0.1");
        }
        this.httpClient = Objects.requireNonNull(httpClient, "httpClient is required");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper is required");
        this.requestTimeout = Objects.requireNonNull(requestTimeout, "requestTimeout is required");
    }

    @Override
    public boolean verify(String publicKeyHex, String domainSeparatedMessage, String signatureHex) {
        if (!local.verify(publicKeyHex, domainSeparatedMessage, signatureHex)) {
            return false;
        }
        try {
            Map<String, Object> rpcBody = Map.of(
                    "jsonrpc", RPC_VERSION,
                    "id", REQUEST_ID,
                    "method", "onxc_verifyWalletBindingSignature",
                    "params", Map.of(
                            "publicKeyHex", publicKeyHex,
                            "challengeMessage", domainSeparatedMessage,
                            "signatureHex", signatureHex
                    )
            );
            String json = objectMapper.writeValueAsString(rpcBody);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(nodeRpcUri)
                    .timeout(requestTimeout)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.limiting(
                    HttpResponse.BodyHandlers.ofString(java.nio.charset.StandardCharsets.UTF_8), MAX_RESPONSE_BYTES));
            if (response.statusCode() != 200 || response.body().isBlank()) {
                return false;
            }
            JsonNode root = objectMapper.reader()
                    .with(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY, DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                    .readTree(response.body());
            JsonNode result = root.path("result");
            return RPC_VERSION.equals(root.path("jsonrpc").textValue())
                    && IntNode.valueOf(REQUEST_ID).equals(root.path("id"))
                    && !root.has("error")
                    && BooleanNode.TRUE.equals(result.path("valid"))
                    && PqcWalletAddressVerifier.hasMatchingAddressBinding(publicKeyHex,
                        result.path("canonicalAddress").textValue(), result.path("algorithm").textValue(),
                        result.path("bindingVersion").textValue());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return false;
        } catch (IOException ex) {
            log.warn("event=PQC_NODE_VERIFICATION_FAILED reason={}", ex.getClass().getSimpleName());
            return false;
        }
    }
}
