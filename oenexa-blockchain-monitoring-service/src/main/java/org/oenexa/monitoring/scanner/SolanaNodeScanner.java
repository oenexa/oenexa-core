package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.entity.ChainType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Component
@RequiredArgsConstructor
@Slf4j
public class SolanaNodeScanner implements BlockchainNodeScanner {

    private final RpcClientProvider rpcClient;

    @Override
    public ChainType getChainType() {
        return ChainType.SOLANA;
    }

    @Override
    public boolean supports(String blockchain) {
        return "SOLANA".equalsIgnoreCase(blockchain);
    }

    @Override
    public Long getLatestBlockNumber(String rpcUrl) {
        JsonNode res = rpcClient.executeJsonRpc(rpcUrl, "getSlot", List.of());
        if (res != null && res.has("result") && res.get("result").isNumber()) {
            return res.get("result").asLong();
        }
        return null;
    }

    @Override
    public List<DetectedTransactionDto> scanBlock(String blockchain, String rpcUrl, Long blockNumber) {
        List<DetectedTransactionDto> detected = new ArrayList<>();
        if (blockNumber == null) return detected;

        try {
            Map<String, Object> config = Map.of(
                    "encoding", "jsonParsed",
                    "maxSupportedTransactionVersion", 0,
                    "transactionDetails", "full"
            );
            JsonNode res = rpcClient.executeJsonRpc(rpcUrl, "getBlock", List.of(blockNumber, config));
            if (res == null || !res.has("result") || res.get("result").isNull()) return detected;

            JsonNode blockNode = res.get("result");
            String blockHash = blockNode.path("blockhash").asText();
            JsonNode transactions = blockNode.path("transactions");

            if (transactions.isArray()) {
                for (JsonNode item : transactions) {
                    JsonNode meta = item.path("meta");
                    if (meta.path("err").isNull()) { // Successful transaction
                        JsonNode tx = item.path("transaction");
                        JsonNode sigs = tx.path("signatures");
                        String signature = sigs.isArray() && sigs.size() > 0 ? sigs.get(0).asText() : UUID.randomUUID().toString();

                        JsonNode instructions = tx.path("message").path("instructions");
                        if (instructions.isArray()) {
                            for (JsonNode ix : instructions) {
                                String program = ix.path("program").asText();
                                JsonNode parsed = ix.path("parsed");
                                String type = parsed.path("type").asText();
                                JsonNode info = parsed.path("info");

                                // 1. SystemProgram Transfer (SOL)
                                if ("system".equals(program) && "transfer".equals(type)) {
                                    String source = info.path("source").asText();
                                    String destination = info.path("destination").asText();
                                    long lamports = info.path("lamports").asLong();

                                    BigDecimal amount = BigDecimal.valueOf(lamports)
                                            .divide(BigDecimal.valueOf(1_000_000_000), 9, RoundingMode.HALF_UP);

                                    detected.add(DetectedTransactionDto.builder()
                                            .txHash(signature)
                                            .blockchain("SOLANA")
                                            .currency("SOL")
                                            .amount(amount)
                                            .senderAddress(source)
                                            .destinationAddress(destination)
                                            .blockNumber(blockNumber)
                                            .blockHash(blockHash)
                                            .isSuccess(true)
                                            .build());
                                }
                                // 2. SPL Token Transfer (USDT / USDC)
                                else if ("spl-token".equals(program) && ("transfer".equals(type) || "transferChecked".equals(type))) {
                                    String source = info.path("source").asText();
                                    String destination = info.path("destination").asText();
                                    BigDecimal tokenAmount = BigDecimal.ZERO;
                                    String tokenSymbol = "USDT";

                                    if (info.has("tokenAmount")) {
                                        tokenAmount = new BigDecimal(info.path("tokenAmount").path("uiAmountString").asText("0"));
                                    } else if (info.has("amount")) {
                                        long raw = info.path("amount").asLong();
                                        tokenAmount = BigDecimal.valueOf(raw).divide(BigDecimal.valueOf(1_000_000), 6, RoundingMode.HALF_UP);
                                    }

                                    if (tokenAmount.compareTo(BigDecimal.ZERO) > 0) {
                                        detected.add(DetectedTransactionDto.builder()
                                                .txHash(signature)
                                                .blockchain("SOLANA")
                                                .currency(tokenSymbol)
                                                .amount(tokenAmount)
                                                .senderAddress(source)
                                                .destinationAddress(destination)
                                                .blockNumber(blockNumber)
                                                .blockHash(blockHash)
                                                .isSuccess(true)
                                                .build());
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to scan Solana block {}: {}", blockNumber, e.getMessage());
        }

        return detected;
    }
}
