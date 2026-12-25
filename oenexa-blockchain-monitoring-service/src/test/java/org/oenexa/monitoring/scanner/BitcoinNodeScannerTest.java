package org.oenexa.monitoring.scanner;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.oenexa.monitoring.entity.ChainType;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class BitcoinNodeScannerTest {
    private static final String HASH = "1".repeat(64);
    private static final String ID = "2".repeat(64);
    private static final String DEST = "bc1qxy2kgdygjrsqtzq2n0yrf2493p83kkfjhx0wlh";
    private final SimulatedRpcClientProvider rpc = new SimulatedRpcClientProvider();
    private final BitcoinNodeScanner scanner = new BitcoinNodeScanner(rpc);

    private void block(String outputs) {
        rpc.setResponse("getblockhash", "{\"result\":\"" + HASH + "\"}");
        rpc.setResponse("getblock", """
                {"result":{"height":42,"hash":"%s","nTx":1,"tx":[{"txid":"%s","vout":[%s]}]}}
                """.formatted(HASH, ID, outputs));
    }

    @Test
    @DisplayName("Given legacy and modern outputs, When scanning, Then sum each destination once and ignore zero or unaddressable outputs")
    void aggregatesPaymentsToSameDestination() {
        // Given
        block("""
                {"n":0,"value":0.00000001,"scriptPubKey":{"address":"%s"}},
                {"n":1,"value":0.00000002,"scriptPubKey":{"addresses":["%s"]}},
                {"n":2,"value":0,"scriptPubKey":{"address":"%s"}},
                {"n":3,"value":0.01,"scriptPubKey":{"type":"nulldata"}},
                {"n":4,"value":0.01,"scriptPubKey":{"addresses":["one","two"]}}
                """.formatted(DEST, DEST, DEST));
        // When
        var results = scanner.scanBlock(" bitcoin_legacy ", "local", 42L);
        // Then
        assertEquals(ChainType.UTXO, scanner.getChainType());
        assertFalse(scanner.supports(null));
        assertEquals(1, results.size());
        assertEquals("BITCOIN_LEGACY", results.getFirst().getBlockchain());
        assertEquals(DEST, results.getFirst().getDestinationAddress());
        assertEquals(new BigDecimal("0.00000003"), results.getFirst().getAmount());
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "0.000000001", "-1", "21000001", "\"1.0\"", "true"})
    @DisplayName("Given a malformed second output, When scanning a block, Then reject the entire block without partial deposits")
    void rejectsInvalidOutput(String amount) {
        // Given
        block("""
                {"n":0,"value":1,"scriptPubKey":{"address":"%s"}},
                {"n":1,"value":%s,"scriptPubKey":{"address":"%s"}}
                """.formatted(DEST, amount, DEST));
        // When
        var rejection = assertThrows(IllegalStateException.class, () -> scanner.scanBlock("BITCOIN", "local", 42L));
        // Then
        assertTrue(rejection.getMessage().contains("block"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"null", "1.5", "-1", "9223372036854775808"})
    @DisplayName("Given a malformed node height, When polling Bitcoin, Then no checkpoint is available")
    void ignoresBadHeight(String value) {
        // Given
        rpc.setResponse("getblockcount", "{\"result\":" + value + "}");
        // When
        var height = scanner.getLatestBlockNumber("local");
        // Then
        assertNull(height);
    }

    @Test
    @DisplayName("Given inconsistent chain data, When polling a block, Then a missing hash or incorrect height fails closed")
    void requiresBlockIdentity() {
        // Given
        block("{\"n\":0,\"value\":1,\"scriptPubKey\":{}}");
        // When
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("BITCOIN", "local", 45L));
        rpc.setResponse("getblockhash", "{\"error\":{\"code\":1}}");
        // Then
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("BITCOIN", "local", 42L));
        assertThrows(IllegalArgumentException.class, () -> scanner.scanBlock("BITCOIN", "local", -1L));
        assertFalse(scanner.supports("ETHEREUM"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"nTxMismatch", "duplicateTx", "nonObjectVout", "sumOverflow"})
    @DisplayName("Given structurally invalid Bitcoin transactions or supply overflow, When scanning, Then reject the block")
    void rejectsStructuralAndSupplyViolations(String scenario) {
        // Given
        rpc.setResponse("getblockhash", "{\"result\":\"" + HASH + "\"}");
        String tx = "{\"txid\":\"" + ID + "\",\"vout\":[{\"n\":0,\"value\":1,\"scriptPubKey\":{\"address\":\"" + DEST + "\"}}]}";
        String body = switch (scenario) {
            case "nTxMismatch" -> "{\"result\":{\"height\":42,\"hash\":\"" + HASH + "\",\"nTx\":2,\"tx\":[" + tx + "]}}";
            case "duplicateTx" -> "{\"result\":{\"height\":42,\"hash\":\"" + HASH + "\",\"nTx\":2,\"tx\":[" + tx + "," + tx + "]}}";
            case "nonObjectVout" -> "{\"result\":{\"height\":42,\"hash\":\"" + HASH + "\",\"nTx\":1,\"tx\":[{\"txid\":\"" + ID + "\",\"vout\":[1]}]}}";
            default -> "{\"result\":{\"height\":42,\"hash\":\"" + HASH + "\",\"nTx\":1,\"tx\":[{\"txid\":\"" + ID + "\",\"vout\":[" +
                    "{\"n\":0,\"value\":15000000,\"scriptPubKey\":{\"address\":\"" + DEST + "\"}}," +
                    "{\"n\":1,\"value\":15000000,\"scriptPubKey\":{\"address\":\"" + DEST + "\"}}]}]}}";
        };
        rpc.setResponse("getblock", body);

        // When
        var error = assertThrows(IllegalStateException.class, () -> scanner.scanBlock("BITCOIN", "local", 42L));

        // Then
        assertTrue(error.getMessage().contains("block"));
    }
}
