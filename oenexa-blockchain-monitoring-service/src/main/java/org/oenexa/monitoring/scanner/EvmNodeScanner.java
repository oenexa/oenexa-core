package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.entity.ChainType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class EvmNodeScanner implements BlockchainNodeScanner {

    private final RpcClientProvider rpcClient;

    private static final Set<String> SUPPORTED_CHAINS = Set.of(
            "ETHEREUM", "BSC", "POLYGON", "ARBITRUM", "OPTIMISM", "BASE", "AVALANCHE"
    );

    // Well-known contract addresses for ERC-20 / BEP-20 tokens
    private static final Map<String, TokenMeta> CONTRACT_MAP = Map.ofEntries(
            // USDT
            Map.entry("0xdac17f958d2ee523a2206206994597c13d831ec7", new TokenMeta("USDT", 6)),
            Map.entry("0x55d398326f99059ff775485246999027b3197955", new TokenMeta("USDT", 18)),
            Map.entry("0xc2132d05d31c914a87c6611c10748aeb04b58e8f", new TokenMeta("USDT", 6)),
            // USDC
            Map.entry("0xa0b86991c6218b36c1d19d4a2e9eb0ce3606eb48", new TokenMeta("USDC", 6)),
            Map.entry("0x3c499c542cef5e3811e1192ce70d8cc03d5c3359", new TokenMeta("USDC", 6)),
            Map.entry("0xaf88d065e77c8cc2239327c5edb3a432268e5831", new TokenMeta("USDC", 6)),
            // LINK
            Map.entry("0x514910771af9ca656af840dff83e8264ecf986ca", new TokenMeta("LINK", 18)),
            Map.entry("0xf97f4df75117a78c1a5a0dbb814af92458539fb4", new TokenMeta("LINK", 18))
    );

    private record TokenMeta(String currency, int decimals) {}

    @Override
    public ChainType getChainType() {
        return ChainType.EVM;
    }

    @Override
    public boolean supports(String blockchain) {
        if (blockchain == null) return false;
        return SUPPORTED_CHAINS.contains(blockchain.trim().toUpperCase());
    }

    @Override
    public Long getLatestBlockNumber(String rpcUrl) {
        JsonNode res = rpcClient.executeJsonRpc(rpcUrl, "eth_blockNumber", List.of());
        if (res != null && res.has("result")) {
            String hex = res.get("result").asText();
            if (hex.startsWith("0x")) {
                return Long.parseLong(hex.substring(2), 16);
            }
        }
        return null;
    }

    @Override
    public List<DetectedTransactionDto> scanBlock(String blockchain, String rpcUrl, Long blockNumber) {
        List<DetectedTransactionDto> detected = new ArrayList<>();
        if (blockNumber == null) return detected;

        try {
            String hexBlock = "0x" + Long.toHexString(blockNumber);
            JsonNode res = rpcClient.executeJsonRpc(rpcUrl, "eth_getBlockByNumber", List.of(hexBlock, true));
            if (res == null || !res.has("result") || res.get("result").isNull()) return detected;

            JsonNode blockNode = res.get("result");
            String blockHash = blockNode.path("hash").asText();
            JsonNode transactions = blockNode.path("transactions");

            if (transactions.isArray()) {
                String chain = blockchain.toUpperCase();
                String nativeSymbol = getNativeSymbol(chain);

                for (JsonNode tx : transactions) {
                    String txHash = tx.path("hash").asText();
                    String from = tx.path("from").asText();
                    String to = tx.path("to").asText();
                    String valueHex = tx.path("value").asText("0x0");
                    String input = tx.path("input").asText("");

                    // Check ERC-20 / BEP-20 token transfer: selector 0xa9059cbb
                    if (input.startsWith("0xa9059cbb") && input.length() >= 74 && to != null) {
                        String contractAddr = to.toLowerCase();
                        TokenMeta meta = CONTRACT_MAP.get(contractAddr);
                        String tokenCurrency = meta != null ? meta.currency() : "USDT";
                        int decimals = meta != null ? meta.decimals() : 18;

                        String destHex = "0x" + input.substring(34, 74);
                        String amountHex = input.substring(74);
                        if (!amountHex.isEmpty()) {
                            BigInteger rawAmount = new BigInteger(amountHex, 16);
                            BigDecimal amount = new BigDecimal(rawAmount)
                                    .divide(BigDecimal.TEN.pow(decimals), decimals, RoundingMode.HALF_UP);

                            if (amount.compareTo(BigDecimal.ZERO) > 0) {
                                detected.add(DetectedTransactionDto.builder()
                                        .txHash(txHash)
                                        .blockchain(chain)
                                        .currency(tokenCurrency)
                                        .amount(amount)
                                        .senderAddress(from)
                                        .destinationAddress(destHex.toLowerCase())
                                        .blockNumber(blockNumber)
                                        .blockHash(blockHash)
                                        .isSuccess(true)
                                        .build());
                                continue;
                            }
                        }
                    }

                    // Native asset transfer (ETH, BNB, MATIC, AVAX)
                    if (to != null && !to.isEmpty() && !"0x0".equals(valueHex) && valueHex.startsWith("0x")) {
                        BigInteger wei = new BigInteger(valueHex.substring(2), 16);
                        BigDecimal amount = new BigDecimal(wei)
                                .divide(BigDecimal.TEN.pow(18), 18, RoundingMode.HALF_UP);

                        if (amount.compareTo(BigDecimal.ZERO) > 0) {
                            detected.add(DetectedTransactionDto.builder()
                                    .txHash(txHash)
                                    .blockchain(chain)
                                    .currency(nativeSymbol)
                                    .amount(amount)
                                    .senderAddress(from)
                                    .destinationAddress(to.toLowerCase())
                                    .blockNumber(blockNumber)
                                    .blockHash(blockHash)
                                    .isSuccess(true)
                                    .build());
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to scan EVM block {} on {}: {}", blockNumber, blockchain, e.getMessage());
        }

        return detected;
    }

    private String getNativeSymbol(String chain) {
        return switch (chain) {
            case "BSC" -> "BNB";
            case "POLYGON" -> "MATIC";
            case "AVALANCHE" -> "AVAX";
            default -> "ETH";
        };
    }
}
