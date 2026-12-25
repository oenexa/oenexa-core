package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.oenexa.monitoring.entity.ChainType;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class SolanaNodeScannerTest {
    private static final String NODE = "local";
    private static final String KEY = "1".repeat(32);
    private static final String SIGNATURE = "2".repeat(87);
    private static final String TRANSFER = """
            {"meta":{"err":null},"transaction":{"signatures":["%s"],"message":{"instructions":[
              {"program":"system","programId":"%s","parsed":{"type":"transfer",
              "info":{"source":"%s","destination":"%s","lamports":18446744073709551615}}}]}}}
            """.formatted(SIGNATURE, KEY, KEY, "3".repeat(44));
    private final SimulatedRpcClientProvider rpc = new SimulatedRpcClientProvider();
    private final SolanaNodeScanner scanner = new SolanaNodeScanner(rpc);

    private void block(String... items) {
        rpc.setResponse("getBlock", """
                {"result":{"blockhash":"%s","transactions":[%s]}}
                """.formatted(KEY, String.join(",", items)));
    }

    @Test
    @DisplayName("Given an unsigned lamport amount, When scanning, Then the full value is retained at nine places")
    void preservesPrecision() {
        // Given
        block(TRANSFER);
        // When
        var amount = scanner.scanBlock("SOLANA", NODE, 8L).getFirst().getAmount();
        // Then
        assertEquals(new BigDecimal("18446744073.709551615"), amount);
        assertEquals(ChainType.SOLANA, scanner.getChainType());
    }

    @ParameterizedTest
    @ValueSource(strings = {"signature","recipient","overflow","fraction","missingStatus","duplicate","truncated"})
    @DisplayName("Given one valid and one invalid transaction, When scanning, Then no partial result can advance the checkpoint")
    void rejectsMalformedBlocks(String scenario) {
        // Given
        String second = TRANSFER.replace(SIGNATURE, "4".repeat(87));
        block(TRANSFER, switch (scenario) {
            case "signature" -> second.replace("\"" + "4".repeat(87) + "\"", "");
            case "recipient" -> second.replace("3".repeat(44), "");
            case "overflow" -> second.replace("18446744073709551615", "18446744073709551616");
            case "fraction" -> second.replace("18446744073709551615", "0.5");
            case "missingStatus" -> second.replace("\"err\":null", "");
            case "duplicate" -> TRANSFER;
            default -> second.replace("instructions", "truncated");
        });
        // When
        var failure = assertThrows(IllegalStateException.class, () -> scanner.scanBlock("SOLANA", NODE, 8L));
        // Then
        assertTrue(failure.getMessage().contains("Solana"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"failed","unknownMint","zero","unrelated"})
    @DisplayName("Given a failed, zero or unsupported transfer, When scanning, Then no native or token payment is created")
    void ignoresNonPayments(String kind) {
        // Given
        block(switch (kind) {
            case "failed" -> TRANSFER.replace("\"err\":null", "\"err\":{\"InstructionError\":[0,1]}");
            case "unknownMint" -> TRANSFER.replace("system", "spl-token").replace("\"lamports\":18446744073709551615", "\"amount\":1000000");
            case "zero" -> TRANSFER.replace("18446744073709551615", "0");
            default -> TRANSFER.replace("transfer", "allocate");
        });
        // When
        var result = scanner.scanBlock("SOLANA", NODE, 8L);
        // Then
        assertTrue(result.isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1","1.5","null","18446744073709551616"})
    @DisplayName("Given an invalid slot or incomplete block, When polling, Then the scanner cannot advance")
    void rejectsUnavailableData(String slot) {
        // Given
        rpc.setResponse("getSlot", "{\"result\":" + slot + "}");
        rpc.setResponse("getBlock", "{\"result\":{}}");
        // When
        Long latest = scanner.getLatestBlockNumber(NODE);
        // Then
        assertNull(latest);
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("SOLANA", NODE, 8L));
        assertThrows(IllegalArgumentException.class, () -> scanner.scanBlock("SOLANA", NODE, null));
    }

    @Test
    @DisplayName("Given a skipped slot, When the next finalized block links across the gap, Then only the confirmed skip advances")
    void validatesSkippedSlot() {
        // Given
        var node = new SimulatedRpcClientProvider() {
            @Override
            public JsonNode executeJsonRpc(String url, String method, Object params) {
                if (method.equals("getBlock") && ((List<?>)params).getFirst().equals(8L)) {
                    var error = new ObjectMapper().createObjectNode();
                    error.putObject("error").put("code", -32007);
                    return error;
                }
                return super.executeJsonRpc(url, method, params);
            }
        };
        var verifier = new SolanaNodeScanner(node);
        node.setResponse("getBlocksWithLimit", "{\"result\":[10]}");
        node.setResponse("getBlock", "{\"result\":{\"parentSlot\":7}}");
        // When
        var result = verifier.scanBlock("SOLANA", NODE, 8L);
        // Then
        assertTrue(result.isEmpty());
        node.setResponse("getBlock", "{\"result\":{\"parentSlot\":8}}");
        assertThrows(IllegalStateException.class, () -> verifier.scanBlock("SOLANA", NODE, 8L));
        node.setResponse("getBlocksWithLimit", "{\"result\":[]}");
        assertThrows(IllegalStateException.class, () -> verifier.scanBlock("SOLANA", NODE, 8L));
        node.setResponse("getBlocksWithLimit", "{\"result\":[7]}");
        assertThrows(IllegalStateException.class, () -> verifier.scanBlock("SOLANA", NODE, 8L));
        node.setResponse("getBlocksWithLimit", "{\"result\":[10]}");
        node.setResponse("getBlock", "{\"result\":null}");
        assertThrows(IllegalStateException.class, () -> verifier.scanBlock("SOLANA", NODE, 8L));
    }

    @Test
    @DisplayName("Given SPL transferChecked instructions, When mint and decimals match a known asset, Then credit exact amount and reject malformed payloads")
    void validatesSplTransferChecked() {
        // Given
        String usdtMint = "Es9vMFrzaCERmJfrF4H2FYD4KCoNkY11McCe8BenwNYB";
        String validSpl = """
                {"meta":{"err":null},"transaction":{"signatures":["%s"],"message":{"instructions":[
                  {"program":"spl-token","parsed":{"type":"transferChecked","info":{
                    "mint":"%s","source":"%s","destination":"%s","tokenAmount":{"amount":"2500000","decimals":6}}}}]}}}
                """.formatted(SIGNATURE, usdtMint, KEY, "3".repeat(44));
        String unknownMintSpl = validSpl.replace(SIGNATURE, "5".repeat(87)).replace(usdtMint, "9".repeat(44));
        String zeroSpl = validSpl.replace(SIGNATURE, "6".repeat(87)).replace("2500000", "0");
        block(validSpl, unknownMintSpl, zeroSpl);

        // When
        var result = scanner.scanBlock("SOLANA", NODE, 8L);

        // Then
        assertFalse(scanner.supports(null));
        assertFalse(scanner.supports("ETHEREUM"));
        assertEquals(1, result.size());
        assertEquals("USDT", result.getFirst().getCurrency());
        assertEquals(new BigDecimal("2.500000"), result.getFirst().getAmount());

        // Malformed SPL decimal/amount/structure checks
        block(validSpl.replace(",\"tokenAmount\":{\"amount\":\"2500000\",\"decimals\":6}", ""));
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("SOLANA", NODE, 8L));
        block(validSpl.replace("\"decimals\":6", "\"decimals\":9"));
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("SOLANA", NODE, 8L));
        block(validSpl.replace("\"amount\":\"2500000\"", "\"amount\":\"18446744073709551616\""));
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("SOLANA", NODE, 8L));
        block(validSpl.replace("\"amount\":\"2500000\"", "\"amount\":\"bad\""));
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("SOLANA", NODE, 8L));
        block("1");
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("SOLANA", NODE, 8L));
        block("{\"meta\":{\"err\":null},\"transaction\":{\"signatures\":[\"" + SIGNATURE + "\"],\"message\":{\"instructions\":[1]}}}");
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("SOLANA", NODE, 8L));
        rpc.setResponse("getBlock", "{\"result\":{\"blockhash\":\"" + KEY + "\",\"transactions\":null}}");
        assertThrows(IllegalStateException.class, () -> scanner.scanBlock("SOLANA", NODE, 8L));
        rpc.setResponse("getSlot", "{}");
        assertNull(scanner.getLatestBlockNumber(NODE));
        rpc.setResponse("getSlot", "{\"error\":{\"code\":-32000}}");
        assertNull(scanner.getLatestBlockNumber(NODE));
        var nullScanner = new SolanaNodeScanner(new RpcClientProvider() {
            @Override public JsonNode executeJsonRpc(String url, String method, Object params) { return null; }
            @Override public String executeHttpGet(String url) { return null; }
        });
        assertNull(nullScanner.getLatestBlockNumber(NODE));
        assertThrows(IllegalStateException.class, () -> nullScanner.scanBlock("SOLANA", NODE, 8L));
    }
}
