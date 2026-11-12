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
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class OenexaNodeScanner implements BlockchainNodeScanner {

    private final RpcClientProvider rpcClient;

    private static final Set<String> SUPPORTED_CHAINS = Set.of(
            "OENEXA", "ONXC", "OENEXA_PQC", "OENEXA_SHIELDED"
    );

    private static final BigDecimal NANO_ONXC_DIVISOR = BigDecimal.valueOf(1_000_000_000L);

    @Override
    public ChainType getChainType() {
        return ChainType.OENEXA_PQC;
    }

    @Override
    public boolean supports(String blockchain) {
        if (blockchain == null) return false;
        return SUPPORTED_CHAINS.contains(blockchain.trim().toUpperCase());
    }

    @Override
    public Long getLatestBlockNumber(String rpcUrl) {
        // Try native onxc_blockHeight first
        JsonNode res = rpcClient.executeJsonRpc(rpcUrl, "onxc_blockHeight", List.of());
        if (res != null && res.has("result") && !res.get("result").isNull()) {
            return parseBlockNumber(res.get("result"));
        }

        // Fallback to web3-compatible eth_blockNumber
        JsonNode ethRes = rpcClient.executeJsonRpc(rpcUrl, "eth_blockNumber", List.of());
        if (ethRes != null && ethRes.has("result") && !ethRes.get("result").isNull()) {
            return parseBlockNumber(ethRes.get("result"));
        }

        return null;
    }

    @Override
    public List<DetectedTransactionDto> scanBlock(String blockchain, String rpcUrl, Long blockNumber) {
        List<DetectedTransactionDto> detected = new ArrayList<>();
        if (blockNumber == null) return detected;

        try {
            // First try onxc_blockByHeight
            JsonNode res = rpcClient.executeJsonRpc(rpcUrl, "onxc_blockByHeight", List.of(blockNumber));
            if (res == null || !res.has("result") || res.get("result").isNull()) {
                // Fallback to eth_getBlockByNumber
                String hexBlock = "0x" + Long.toHexString(blockNumber);
                res = rpcClient.executeJsonRpc(rpcUrl, "eth_getBlockByNumber", List.of(hexBlock, true));
            }

            if (res == null || !res.has("result") || res.get("result").isNull()) {
                return detected;
            }

            JsonNode blockNode = res.get("result");
            String blockHash = blockNode.path("hash").asText();
            JsonNode transactions = blockNode.path("transactions");

            if (transactions.isArray()) {
                for (JsonNode tx : transactions) {
                    String txHash = tx.path("hash").asText();
                    String from = tx.path("from").asText();
                    String to = tx.path("to").asText();

                    BigDecimal amount = parseAmountInOnxc(tx);
                    if (amount != null && amount.compareTo(BigDecimal.ZERO) > 0) {
                        detected.add(DetectedTransactionDto.builder()
                                .txHash(txHash)
                                .blockchain("OENEXA")
                                .currency("ONXC")
                                .amount(amount)
                                .senderAddress(from)
                                .destinationAddress(to != null ? to.toLowerCase() : null)
                                .blockNumber(blockNumber)
                                .blockHash(blockHash)
                                .isSuccess(true)
                                .build());
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to scan OENEXA block {} on {}: {}", blockNumber, blockchain, e.getMessage());
        }

        return detected;
    }

    private Long parseBlockNumber(JsonNode node) {
        if (node.isIntegralNumber()) {
            return node.asLong();
        }
        String text = node.asText().trim();
        if (text.startsWith("0x") || text.startsWith("0X")) {
            return Long.parseLong(text.substring(2), 16);
        }
        return Long.parseLong(text);
    }

    private BigDecimal parseAmountInOnxc(JsonNode tx) {
        JsonNode amountNode = tx.get("amount");
        if (amountNode == null || amountNode.isNull()) {
            // Check value field
            amountNode = tx.get("value");
        }
        if (amountNode == null || amountNode.isNull()) {
            return null;
        }

        if (amountNode.isIntegralNumber()) {
            long nanoOnxc = amountNode.asLong();
            return BigDecimal.valueOf(nanoOnxc).divide(NANO_ONXC_DIVISOR, 9, RoundingMode.HALF_UP);
        }

        String text = amountNode.asText().trim();
        if (text.isEmpty() || "0".equals(text) || "0x0".equalsIgnoreCase(text)) {
            return BigDecimal.ZERO;
        }

        BigInteger raw;
        if (text.startsWith("0x") || text.startsWith("0X")) {
            raw = new BigInteger(text.substring(2), 16);
        } else {
            raw = new BigInteger(text);
        }

        return new BigDecimal(raw).divide(NANO_ONXC_DIVISOR, 9, RoundingMode.HALF_UP);
    }
}
