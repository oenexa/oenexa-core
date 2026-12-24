package org.oenexa.security.pqc;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class NodeRpcPqcSignatureVerifierTest {
    @Test
    @DisplayName("Given a real wallet proof, When the remote node responds, Then only an exact matching JSON-RPC success is accepted")
    void requiresBothLocalAndNodeVerification() throws Exception {
        // Given
        var proof = MlDsa65WalletSignatureVerifierTest.nodeProof();
        String key = proof.getProperty("publicKeyHex");
        String message = proof.getProperty("challengeMessage");
        String signature = proof.getProperty("signatureHex");
        String address = proof.getProperty("address");
        String valid = """
                {"jsonrpc":"2.0","id":1,"result":{"valid":true,"canonicalAddress":"%s",
                "algorithm":"ML-DSA-65","bindingVersion":"v1"}}
                """.formatted(address);
        var body = new AtomicReference<>(valid);
        var status = new AtomicInteger(200);
        var calls = new AtomicInteger();
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            calls.incrementAndGet();
            byte[] bytes = body.get().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status.get(), bytes.length);
            try (var out = exchange.getResponseBody()) {
                out.write(bytes);
            }
        });
        server.start();
        var verifier = new NodeRpcPqcSignatureVerifier("http://127.0.0.1:" + server.getAddress().getPort());
        try {
            // When
            boolean validProof = verifier.verify(key, message, signature);
            boolean tampered = verifier.verify(key, message + "0", signature);

            // Then
            assertTrue(validProof);
            assertFalse(tampered);
            assertFalse(verifier.verify(null, message, signature));
            assertFalse(verifier.verify(key, null, signature));
            assertFalse(verifier.verify(key, message, null));
            assertEquals(1, calls.get(), "invalid proofs must never be forwarded");
            for (String invalid : new String[] {
                    valid.replace("2.0", "1.0"), valid.replace("\"id\":1", "\"id\":2"),
                    valid.replace("true", "\"true\""), valid.replace("true", "false"),
                    valid.replace(address, "0x00"), valid.replace("ML-DSA-65", "ML-DSA-44"),
                    valid.replace("v1", "v2"), valid.replace("\"result\"", "\"error\":{},\"result\""),
                    "{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":{\"valid\":true}}", "{}", " ", "malformed",
                    valid + "{}", valid.replace("\"valid\":true", "\"valid\":false,\"valid\":true"), valid + " ".repeat(4096)
            }) {
                body.set(invalid);
                assertFalse(verifier.verify(key, message, signature));
            }
            status.set(500);
            body.set(valid);
            assertFalse(verifier.verify(key, message, signature));
            Thread.currentThread().interrupt();
            try {
                assertFalse(verifier.verify(key, message, signature));
                assertTrue(Thread.currentThread().isInterrupted());
            } finally {
                Thread.interrupted();
            }
        } finally {
            server.stop(0);
        }
        assertFalse(verifier.verify(key, message, signature));
    }

    @Test
    @DisplayName("Given a node endpoint, When the verifier is configured, Then only TLS or explicit loopback development endpoints are allowed")
    void enforcesTransport() {
        // Given
        String tls = "https://node.example.invalid/rpc";

        // When
        var client = new NodeRpcPqcSignatureVerifier(tls);

        // Then
        assertNotNull(client);
        assertThrows(IllegalArgumentException.class, () -> new NodeRpcPqcSignatureVerifier(null));
        assertThrows(IllegalArgumentException.class, () -> new NodeRpcPqcSignatureVerifier(" "));
        assertThrows(IllegalArgumentException.class, () -> new NodeRpcPqcSignatureVerifier("http://node.example.invalid"));
        assertThrows(IllegalArgumentException.class, () -> new NodeRpcPqcSignatureVerifier("https:///path"));
        assertThrows(IllegalArgumentException.class, () -> new NodeRpcPqcSignatureVerifier("https://user@node.example.invalid"));
    }
}
