package org.oenexa.monitoring.scanner;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.oenexa.monitoring.entity.ChainType;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

class EvmNodeScannerTest {
    private static final String HASH = "0x" + "1".repeat(64);
    private static final String TX = "0x" + "2".repeat(64);
    private static final String SENDER = "0x" + "3".repeat(40);
    private static final String DEST = "0x" + "4".repeat(40);
    private static final String TOKEN = "0xdac17f958d2ee523a2206206994597c13d831ec7";
    private static final String CALL = "0xa9059cbb" + "0".repeat(24) + DEST.substring(2) + "0".repeat(63) + "1";
    private final SimulatedRpcClientProvider rpc = new SimulatedRpcClientProvider();
    private final EvmNodeScanner scanner = new EvmNodeScanner(rpc);

    private void block(String recipient, String amount, String input) {
        rpc.setResponse("eth_getBlockByNumber", """
                {"result":{"number":"0x2a","hash":"%s","transactions":[
                    {"hash":"%s","from":"%s","to":"%s","value":"%s","input":"%s"}]}}
                """.formatted(HASH, TX, SENDER, recipient, amount, input));
    }

    private void receipt(String txId, String status, String logs) {
        rpc.setResponse("eth_getTransactionReceipt", """
                {"result":{"transactionHash":"%s","blockHash":"%s","blockNumber":"0x2a","status":"%s","logs":[%s]}}
                """.formatted(txId, HASH, status, logs));
    }

    @ParameterizedTest
    @CsvSource({"ETHEREUM,ETH", "BSC,BNB", "POLYGON,MATIC", "AVALANCHE,AVAX"})
    @DisplayName("Given a successful receipt, When reading one wei, Then preserve precision and chain-specific currency")
    void verifiesNativeTransfer(String chain, String currency) {
        // Given
        block(DEST, "0x1", "0x");
        receipt(TX, "0x1", "");
        // When
        var results = scanner.scanBlock(chain, "local", 42L);
        // Then
        assertEquals(ChainType.EVM, scanner.getChainType());
        assertFalse(scanner.supports(null));
        assertEquals(1, results.size());
        assertEquals(currency, results.getFirst().getCurrency());
        assertEquals(new BigDecimal("0.000000000000000001"), results.getFirst().getAmount());
    }

    @Test
    @DisplayName("Given failed or unverified receipts, When polling Ethereum, Then skip reverts and reject missing or mismatched receipts")
    void checksReceipts() {
        // Given
        block(DEST, "0x1", "0x");
        receipt(TX, "0x0", "");
        // When
        var reverted = scanner.scanBlock("ETHEREUM", "local", 42L);
        // Then
        assertTrue(reverted.isEmpty());
        receipt(HASH, "0x1", "");
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("ETHEREUM", "local", 42L));
        rpc.setResponse("eth_getTransactionReceipt", "{}");
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("ETHEREUM", "local", 42L));
    }

    @ParameterizedTest
    @CsvSource({"ETHEREUM,unknown", "BSC,known", "ETHEREUM,known"})
    @DisplayName("Given a transfer call without a matching event, When scanning, Then never credit tokens on calldata alone")
    void ignoresUnverifiedTokenCalls(String chain, String contract) {
        // Given
        block(contract.equals("known") ? TOKEN : DEST, "0x0", CALL);
        receipt(TX, "0x1", "");
        // When
        var results = scanner.scanBlock(chain, "local", 42L);
        // Then
        assertTrue(results.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0x", "0x-1", "0x00", "0x8000000000000000", "44", "0xG"})
    @DisplayName("Given an invalid EVM height, When polling, Then no checkpoint is available")
    void ignoresBadHeight(String value) {
        // Given
        rpc.setResponse("eth_blockNumber", "{\"result\":\"" + value + "\"}");
        // When
        var result = scanner.getLatestBlockNumber("local");
        // Then
        assertNull(result);
    }

    @Test
    @DisplayName("Given incomplete or incorrectly identified blocks, When scanning, Then no partial data can advance the checkpoint")
    void requiresBlockIdentity() {
        // Given
        block(DEST, "0x01", "0x");
        // When
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("ETHEREUM", "local", 42L));
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("ETHEREUM", "local", 7L));
        rpc.setResponse("eth_getBlockByNumber", "{\"error\":{\"code\":1}}");
        // Then
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("ETHEREUM", "local", 42L));
        assertThrows(IllegalArgumentException.class, () -> scanner.scanBlock("ETHEREUM", "local", null));
    }

    @Test
    @DisplayName("Given verified ERC-20 logs, When scanning, Then credit matching chain contracts and skip removed, foreign-chain, or non-transfer logs")
    void verifiesErc20LogsAndChainScope() {
        // Given
        String transferTopic = "0xddf252ad1be2c89b69c2b068fc378daa952ba7f163c4a11628f55a4df523b3ef";
        String paddedFrom = "0x" + "0".repeat(24) + SENDER.substring(2);
        String paddedTo = "0x" + "0".repeat(24) + DEST.substring(2);
        String amountHex = "0x" + "0".repeat(56) + "05f5e100";
        String validLog = """
                {"address":"%s","topics":["%s","%s","%s"],"data":"%s"}
                """.formatted(TOKEN, transferTopic, paddedFrom, paddedTo, amountHex);
        String removedLog = """
                {"address":"%s","removed":true,"topics":["%s","%s","%s"],"data":"%s"}
                """.formatted(TOKEN, transferTopic, paddedFrom, paddedTo, amountHex);
        String foreignLog = """
                {"address":"%s","topics":["%s","%s","%s"],"data":"%s"}
                """.formatted(DEST, transferTopic, paddedFrom, paddedTo, amountHex);
        String approvalLog = """
                {"address":"%s","topics":["0x8c5be1e5ebec7d5bd14f71427d1e84f3dd0314c0f7b2291e5b200ac8c7c3b925","%s","%s"],"data":"%s"}
                """.formatted(TOKEN, paddedFrom, paddedTo, amountHex);
        block(TOKEN, "0x0", "0x");
        receipt(TX, "0x1", String.join(",", validLog, removedLog, foreignLog, approvalLog));

        // When
        var ethResults = scanner.scanBlock("ETHEREUM", "local", 42L);
        var bscResults = scanner.scanBlock("BSC", "local", 42L);

        // Then
        assertEquals(1, ethResults.size());
        assertEquals("USDT", ethResults.getFirst().getCurrency());
        assertEquals(new BigDecimal("100.000000"), ethResults.getFirst().getAmount());
        assertTrue(bscResults.isEmpty(), "Ethereum USDT contract must not be credited on BSC");
    }

    @ParameterizedTest
    @ValueSource(strings = {"noTxsArray", "badTxObject", "duplicateTx", "badTo", "uint256Overflow", "badLogAddress", "badLogTopic", "nullLogTopic"})
    @DisplayName("Given malformed EVM transaction or log fields, When scanning, Then reject the entire block")
    void rejectsMalformedTransactionsAndLogs(String scenario) {
        // Given
        String transferTopic = "0xddf252ad1be2c89b69c2b068fc378daa952ba7f163c4a11628f55a4df523b3ef";
        String paddedFrom = "0x" + "0".repeat(24) + SENDER.substring(2);
        String paddedTo = "0x" + "0".repeat(24) + DEST.substring(2);
        String txJson = "{\"hash\":\"%s\",\"from\":\"%s\",\"to\":\"%s\",\"value\":\"0x0\",\"input\":\"0x\"}"
                .formatted(TX, SENDER, TOKEN);
        switch (scenario) {
            case "noTxsArray" -> rpc.setResponse("eth_getBlockByNumber",
                    "{\"result\":{\"number\":\"0x2a\",\"hash\":\"" + HASH + "\",\"transactions\":null}}");
            case "badTxObject" -> rpc.setResponse("eth_getBlockByNumber",
                    "{\"result\":{\"number\":\"0x2a\",\"hash\":\"" + HASH + "\",\"transactions\":[{\"hash\":\"bad\"}]}}");
            case "duplicateTx" -> {
                rpc.setResponse("eth_getBlockByNumber",
                        "{\"result\":{\"number\":\"0x2a\",\"hash\":\"" + HASH + "\",\"transactions\":[" + txJson + "," + txJson + "]}}");
                receipt(TX, "0x1", "");
            }
            case "badTo" -> block("0x1234", "0x0", "0x");
            case "uint256Overflow" -> block(DEST, "0x1" + "0".repeat(64), "0x");
            case "badLogAddress" -> {
                block(TOKEN, "0x0", "0x");
                receipt(TX, "0x1", "{\"address\":\"bad\"}");
            }
            case "badLogTopic" -> {
                block(TOKEN, "0x0", "0x");
                receipt(TX, "0x1", "{\"address\":\"" + TOKEN + "\",\"topics\":[\"" + transferTopic + "\",\"0x" + "f".repeat(64) + "\",\"" + paddedTo + "\"],\"data\":\"0x" + "0".repeat(64) + "\"}");
            }
            default -> {
                block(TOKEN, "0x0", "0x");
                receipt(TX, "0x1", "{\"address\":\"" + TOKEN + "\",\"topics\":[\"" + transferTopic + "\",null,\"" + paddedFrom + "\"],\"data\":\"0x" + "0".repeat(64) + "\"}");
            }
        }

        // When
        var error = assertThrows(IllegalStateException.class, () -> scanner.scanBlock("ETHEREUM", "local", 42L));

        // Then
        assertTrue(error.getMessage().contains("EVM"));
    }
}
