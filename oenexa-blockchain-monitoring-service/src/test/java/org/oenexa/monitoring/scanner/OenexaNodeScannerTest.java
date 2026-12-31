package org.oenexa.monitoring.scanner;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.oenexa.monitoring.entity.ChainType;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class OenexaNodeScannerTest {
    private final SimulatedRpcClientProvider rpc = new SimulatedRpcClientProvider();
    private final OenexaNodeScanner scanner = new OenexaNodeScanner(rpc);
    private static final String HASH = "a".repeat(64);
    private static final String TX = """
            {"type":1,"hash":"0x%s","from":"0x%s","to":"0x%s","amount":18446744073709551615}
            """.formatted(HASH, HASH, "b".repeat(64));

    private String block(int count, String items) {
        return "{\"result\":{\"height\":7,\"hash\":\"" + HASH + "\",\"tx_count\":" + count + items + "}}";
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "{}", "{\"error\":{\"code\":-32603}}", "{\"result\":{}}",
            "truncated", "wrongHeight", "badAmount", "duplicate", "badAddress", "nullArray"})
    @DisplayName("Given incomplete or inconsistent node data, When scanning, Then the checkpoint cannot advance on partial results")
    void rejectsIncompleteBlocks(String scenario) {
        // Given
        String valid = block(1, ",\"transactions\":[" + TX + "]");
        rpc.setResponse("onxc_blockByHeight", switch (scenario) {
            case "truncated" -> block(1, "");
            case "nullArray" -> block(0, ",\"transactions\":null");
            case "wrongHeight" -> valid.replace("height\":7", "height\":8");
            case "badAmount" -> block(2, ",\"transactions\":[" + TX + "," +
                    TX.replace("18446744073709551615", "18446744073709551616").replaceFirst(HASH, "c".repeat(64)) + "]");
            case "duplicate" -> block(2, ",\"transactions\":[" + TX + "," + TX + "]");
            case "badAddress" -> valid.replace("b".repeat(64), "bad");
            default -> scenario;
        });
        // When
        var error = assertThrows(IllegalStateException.class, () -> scanner.scanBlock("ONXC", "local", 7L));
        // Then
        assertTrue(error.getMessage().contains("block"));
    }

    @Test
    @DisplayName("Given a zero transaction count, When the Go node omits transactions, Then the block is empty")
    void acceptsEmptyBlock() {
        // Given
        rpc.setResponse("onxc_blockByHeight", block(0, ""));
        // When
        var result = scanner.scanBlock("ONXC", "local", 7L);
        // Then
        assertTrue(result.isEmpty());
        assertEquals(ChainType.OENEXA_PQC, scanner.getChainType());
    }

    @Test
    @DisplayName("Given the node RPC alias, When scanning transfers and other operations, Then only exact unsigned transfer amounts are observed")
    void readsUnsignedAmount() {
        // Given
        String unsupported = "{\"error\":{\"code\":-32601}}";
        rpc.setResponse("onxc_blockByHeight", unsupported);
        rpc.setResponse("onxc_blockHeight", unsupported);
        rpc.setResponse("eth_blockNumber", "{\"result\":\"0x8\"}");
        rpc.setResponse("eth_getBlockByNumber", block(3, ",\"transactions\":[" + TX + "," +
                TX.replace("type\":1", "type\":2").replaceFirst(HASH, "c".repeat(64)) + "," +
                TX.replace("18446744073709551615", "0").replaceFirst(HASH, "d".repeat(64)) + "]"));
        // When
        var result = scanner.scanBlock("ONXC", "local", scanner.getLatestBlockNumber("local"));
        // Then
        assertEquals(1, result.size());
        assertFalse(result.getFirst().isSuccess());
        assertEquals(new BigDecimal("18446744073.709551615"), result.getFirst().getAmount());
    }

    @Test
    @DisplayName("Given an unsupported network, When scanning, Then reject the request before reading a block")
    void requiresNativeNetwork() {
        // Given
        rpc.setResponse("onxc_blockHeight", "{\"result\":\"7\"}");
        // When
        var height = scanner.getLatestBlockNumber("local");
        // Then
        assertEquals(6L, height);
        assertThrows(IllegalArgumentException.class, () -> scanner.scanBlock("BTC", "local", height));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0","-1","18446744073709551616","1.5","true","\"42x\"","{}","null","missing","\"0x-1\"","\"0xffffffffffffffff\""})
    @DisplayName("Given an invalid height, When polling the chain, Then no height is available")
    void rejectsInvalidHeight(String height) {
        // Given
        rpc.setResponse("onxc_blockHeight", height.equals("missing") ? "{}" : "{\"result\":" + height + "}");
        // When
        var latest = scanner.getLatestBlockNumber("local");
        // Then
        assertNull(latest);
    }
}
