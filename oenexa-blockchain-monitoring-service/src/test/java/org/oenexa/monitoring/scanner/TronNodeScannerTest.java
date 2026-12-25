package org.oenexa.monitoring.scanner;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.oenexa.monitoring.entity.ChainType;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class TronNodeScannerTest {

    private static final String BLOCK_ID = "a".repeat(64);
    private static final String TX_ID = "b".repeat(64);
    private static final String SENDER = "41" + "1".repeat(40);
    private static final String DEST = "T" + "2".repeat(33);

    private static final String TRANSFER_TX = """
            {"txID":"%s","ret":[{"contractRet":"SUCCESS"}],"raw_data":{"contract":[
              {"type":"TransferContract","parameter":{"value":{"owner_address":"%s","to_address":"%s","amount":18446744073709551615}}}]}}
            """.formatted(TX_ID, SENDER, DEST);

    private static String blockJson(long height, String txsFragment) {
        return "{\"blockID\":\"" + BLOCK_ID + "\",\"block_header\":{\"raw_data\":{\"number\":" + height + "}}" + txsFragment + "}";
    }

    @Test
    @DisplayName("Given a valid TRON block via RPC and HTTP, When scanning TransferContract, Then preserve unsigned sun precision and ignore non-transfer contracts")
    void scansValidTronBlockAndIgnoresUnverifiedSmartContracts() {
        // Given
        SimulatedRpcClientProvider rpc = new SimulatedRpcClientProvider();
        String otherTx = """
                {"txID":"%s","ret":[{"contractRet":"SUCCESS"}],"raw_data":{"contract":[
                  {"type":"TriggerSmartContract","parameter":{"value":{"owner_address":"%s","data":"a9059cbb%s"}}}]}}
                """.formatted("c".repeat(64), SENDER, "0".repeat(128));
        String revertedTx = TRANSFER_TX.replace(TX_ID, "d".repeat(64)).replace("SUCCESS", "REVERT");
        String zeroTx = TRANSFER_TX.replace(TX_ID, "e".repeat(64)).replace("18446744073709551615", "0");
        rpc.setResponse("wallet/getblockbynum",
                blockJson(77L, ",\"transactions\":[" + TRANSFER_TX + "," + otherTx + "," + revertedTx + "," + zeroTx + "]"));
        TronNodeScanner scanner = new TronNodeScanner(rpc);

        // When
        var detected = scanner.scanBlock(" tron ", "http://tron-node", 77L);

        // Then
        assertEquals(ChainType.TRON, scanner.getChainType());
        assertTrue(scanner.supports("TRON"));
        assertFalse(scanner.supports(null));
        assertFalse(scanner.supports("ETHEREUM"));
        assertEquals(1, detected.size());
        assertEquals("TRX", detected.getFirst().getCurrency());
        assertEquals(new BigDecimal("18446744073709.551615"), detected.getFirst().getAmount());
        assertEquals(DEST, detected.getFirst().getDestinationAddress());
    }

    @Test
    @DisplayName("Given an empty TRON block with omitted transactions array, When scanning via HTTP fallback, Then return an empty list")
    void acceptsEmptyBlockViaHttpFallback() {
        // Given
        RpcClientProvider httpOnly = new RpcClientProvider() {
            @Override
            public com.fasterxml.jackson.databind.JsonNode executeJsonRpc(String rpcUrl, String method, Object params) {
                return null;
            }

            @Override
            public String executeHttpGet(String url) {
                return blockJson(15L, "");
            }
        };
        TronNodeScanner scanner = new TronNodeScanner(httpOnly);

        // When
        var result = scanner.scanBlock("TRON", "http://tron-node", 15L);

        // Then
        assertTrue(result.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "null", " ", "{", "{\"block_header\":{\"raw_data\":{\"number\":1}},\"block_header\":{\"raw_data\":{\"number\":2}}}",
            "{\"block_header\":{\"raw_data\":{\"number\":-1}}}",
            "{\"block_header\":{\"raw_data\":{\"number\":1.5}}}",
            "{\"block_header\":{\"raw_data\":{\"number\":9223372036854775808}}}",
            "[]"
    })
    @DisplayName("Given malformed or ambiguous getnowblock payloads, When polling TRON height, Then return null")
    void rejectsMalformedNowBlock(String body) {
        // Given
        RpcClientProvider client = new RpcClientProvider() {
            @Override
            public com.fasterxml.jackson.databind.JsonNode executeJsonRpc(String rpcUrl, String method, Object params) {
                return null;
            }

            @Override
            public String executeHttpGet(String url) {
                return "null".equals(body) ? null : body;
            }
        };
        TronNodeScanner scanner = new TronNodeScanner(client);

        // When
        Long latest = scanner.getLatestBlockNumber("http://tron-node");

        // Then
        assertNull(latest);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "missing", "wrongHeight", "badBlockId", "nonArrayTxs", "nonObjectTx",
            "duplicateTx", "missingRet", "emptyContract", "badAddress", "negativeAmount", "overflowAmount", "stringAmount"
    })
    @DisplayName("Given incomplete or inconsistent TRON block data, When scanning, Then fail closed without partial results")
    void rejectsMalformedBlocks(String scenario) {
        // Given
        SimulatedRpcClientProvider rpc = new SimulatedRpcClientProvider();
        String payload = switch (scenario) {
            case "missing" -> null;
            case "wrongHeight" -> blockJson(78L, ",\"transactions\":[]");
            case "badBlockId" -> blockJson(77L, ",\"transactions\":[]").replace(BLOCK_ID, "short");
            case "nonArrayTxs" -> blockJson(77L, ",\"transactions\":{}");
            case "nonObjectTx" -> blockJson(77L, ",\"transactions\":[1]");
            case "duplicateTx" -> blockJson(77L, ",\"transactions\":[" + TRANSFER_TX + "," + TRANSFER_TX + "]");
            case "missingRet" -> blockJson(77L, ",\"transactions\":[" + TRANSFER_TX.replace("\"ret\":[{\"contractRet\":\"SUCCESS\"}],", "") + "]");
            case "emptyContract" -> blockJson(77L, ",\"transactions\":[{\"txID\":\"" + TX_ID + "\",\"ret\":[{\"contractRet\":\"SUCCESS\"}],\"raw_data\":{\"contract\":[]}}]");
            case "badAddress" -> blockJson(77L, ",\"transactions\":[" + TRANSFER_TX.replace(DEST, "invalid-addr") + "]");
            case "negativeAmount" -> blockJson(77L, ",\"transactions\":[" + TRANSFER_TX.replace("18446744073709551615", "-1") + "]");
            case "overflowAmount" -> blockJson(77L, ",\"transactions\":[" + TRANSFER_TX.replace("18446744073709551615", "18446744073709551616") + "]");
            default -> blockJson(77L, ",\"transactions\":[" + TRANSFER_TX.replace("18446744073709551615", "\"100\"") + "]");
        };
        RpcClientProvider client = new RpcClientProvider() {
            @Override
            public com.fasterxml.jackson.databind.JsonNode executeJsonRpc(String rpcUrl, String method, Object params) {
                if (payload == null) return null;
                rpc.setResponse("wallet/getblockbynum", payload);
                return rpc.executeJsonRpc(rpcUrl, method, params);
            }

            @Override
            public String executeHttpGet(String url) {
                return null;
            }
        };
        TronNodeScanner scanner = new TronNodeScanner(client);

        // When
        var error = assertThrows(IllegalStateException.class, () -> scanner.scanBlock("TRON", "http://tron-node", 77L));

        // Then
        assertTrue(error.getMessage().contains("TRON"));
        assertThrows(IllegalArgumentException.class, () -> scanner.scanBlock("ETH", "http://tron-node", 77L));
        assertThrows(IllegalArgumentException.class, () -> scanner.scanBlock("TRON", "http://tron-node", null));
        assertThrows(IllegalArgumentException.class, () -> scanner.scanBlock("TRON", "http://tron-node", -1L));
    }
}
