package org.oenexa.withdrawal.service;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.oenexa.withdrawal.service.MultiChainRpcBroadcaster.BroadcastChain;
import org.oenexa.withdrawal.service.MultiChainRpcBroadcaster.BroadcastResult;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Phase CUSTODY-2 MultiChainRpcBroadcaster BDD Test Suite")
class MultiChainRpcBroadcasterTest {

    @Test
    @DisplayName("Given a loopback node, When broadcasting, Then the live switch allows EVM and Bitcoin but never native ONXC")
    void givenBroadcaster_whenFailClosedVsLive_thenEnforcesSafetyAndBroadcasts() throws Exception {
        // Given
        MultiChainRpcBroadcaster disabled = new MultiChainRpcBroadcaster(false, "http://127.0.0.1:1", "http://127.0.0.1:1", "http://127.0.0.1:1");
        assertThrows(IllegalStateException.class, () -> disabled.broadcastSignedTransaction(BroadcastChain.EVM, "0x02f8"));
        assertThrows(IllegalArgumentException.class, () -> disabled.broadcastSignedTransaction(null, "0x02f8"));
        assertThrows(IllegalArgumentException.class, () -> disabled.broadcastSignedTransaction(BroadcastChain.ONXC, " "));

        // Local mock JSON-RPC node
        final String[] rpcResp = {"{\"jsonrpc\":\"2.0\",\"id\":1,\"result\":\"0xabc123def456\"}"};
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            byte[] bytes = rpcResp[0].getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();
        try {
            String url = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
            MultiChainRpcBroadcaster live = new MultiChainRpcBroadcaster(true, url, url, url);

            // When
            BroadcastResult evm = live.broadcastSignedTransaction(BroadcastChain.EVM, "0x02f870");
            var blocked = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                    () -> live.broadcastSignedTransaction(BroadcastChain.ONXC, "0xdeadbeef"));
            BroadcastResult btc = live.broadcastSignedTransaction(BroadcastChain.BITCOIN, "0200000001");

            // Then
            assertEquals(400, blocked.getStatusCode().value());
            assertEquals("0xabc123def456", evm.txHash());
            assertEquals("0xabc123def456", btc.txHash());
            assertTrue(evm.liveBroadcast());

            // RPC error fails closed
            rpcResp[0] = "{\"jsonrpc\":\"2.0\",\"id\":1,\"error\":{\"code\":-32000,\"message\":\"insufficient funds\"}}";
            assertThrows(IllegalStateException.class, () -> live.broadcastSignedTransaction(BroadcastChain.EVM, "0x02f870"));
        } finally {
            server.stop(0);
        }
    }
}
