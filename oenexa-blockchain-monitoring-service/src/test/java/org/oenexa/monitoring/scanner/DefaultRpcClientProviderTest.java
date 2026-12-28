package org.oenexa.monitoring.scanner;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class DefaultRpcClientProviderTest {
    private final DefaultRpcClientProvider client = new DefaultRpcClientProvider();
    private HttpServer server;
    private String url;
    private volatile String reply = "{\"id\":1,\"jsonrpc\":\"2.0\",\"result\":42}";

    @BeforeEach
    void startNode() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            try (exchange) {
                var bytes = reply.getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(exchange.getRequestURI().getPath().equals("/") ? 200 : 503, bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
        url = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterEach
    void stopNode() {
        server.stop(0);
    }

    @Test
    @DisplayName("Given a loopback node, When reading valid RPC and HTTP responses, Then both preserve the reported height")
    void readsValidReplies() {
        // Given
        String endpoint = url + "/";
        // When
        var rpc = client.executeJsonRpc(endpoint, "onxc_blockHeight", List.of());
        var http = client.executeHttpGet(endpoint);
        // Then
        assertEquals(42, rpc.required("result").intValue());
        assertEquals(reply, http);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{", " ", "{\"result\":1,\"result\":2}", "{\"result\":1} {}",
            "{\"result\":{\"amount\":1,\"amount\":2}}"})
    @DisplayName("Given ambiguous or malformed JSON, When requesting chain data, Then the scanner receives no response")
    void rejectsAmbiguousReplies(String body) {
        // Given
        reply = body;
        // When
        var result = client.executeJsonRpc(url, "onxc_blockHeight", List.of());
        // Then
        assertNull(result);
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {" ", "invalid URI", "/unavailable"})
    @DisplayName("Given an invalid endpoint or HTTP failure, When reading chain data, Then neither transport supplies a result")
    void handlesFailures(String input) {
        // Given
        String endpoint = "/unavailable".equals(input) ? url + input : input;
        // When
        var rpc = client.executeJsonRpc(endpoint, "onxc_blockHeight", List.of());
        var http = client.executeHttpGet(endpoint);
        // Then
        assertNull(rpc);
        assertNull(http);
    }
}
