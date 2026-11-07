package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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

@Component
@RequiredArgsConstructor
@Slf4j
public class TronNodeScanner implements BlockchainNodeScanner {

    private final RpcClientProvider rpcClient;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public ChainType getChainType() {
        return ChainType.TRON;
    }

    @Override
    public boolean supports(String blockchain) {
        return "TRON".equalsIgnoreCase(blockchain);
    }

    @Override
    public Long getLatestBlockNumber(String rpcUrl) {
        try {
            String res = rpcClient.executeHttpGet(rpcUrl + "/wallet/getnowblock");
            if (res != null) {
                JsonNode node = objectMapper.readTree(res);
                return node.path("block_header").path("raw_data").path("number").asLong();
            }
        } catch (Exception e) {
            log.debug("Tron getnowblock failed: {}", e.getMessage());
        }
        return null;
    }

    @Override
    public List<DetectedTransactionDto> scanBlock(String blockchain, String rpcUrl, Long blockNumber) {
        List<DetectedTransactionDto> detected = new ArrayList<>();
        if (blockNumber == null) return detected;

        try {
            // TRON wallet/getblockbynum
            JsonNode payload = rpcClient.executeJsonRpc(rpcUrl, "wallet/getblockbynum", List.of(blockNumber));
            if (payload == null) {
                String res = rpcClient.executeHttpGet(rpcUrl + "/wallet/getblockbynum?num=" + blockNumber);
                if (res != null) {
                    payload = objectMapper.readTree(res);
                }
            }
            if (payload == null) return detected;

            String blockHash = payload.path("blockID").asText();
            JsonNode transactions = payload.path("transactions");

            if (transactions.isArray()) {
                for (JsonNode tx : transactions) {
                    String txID = tx.path("txID").asText();
                    JsonNode rawData = tx.path("raw_data");
                    JsonNode contractArray = rawData.path("contract");

                    if (contractArray.isArray() && contractArray.size() > 0) {
                        JsonNode contract = contractArray.get(0);
                        String type = contract.path("type").asText();
                        JsonNode value = contract.path("parameter").path("value");

                        // 1. Native TRX Transfer
                        if ("TransferContract".equals(type)) {
                            String ownerAddress = value.path("owner_address").asText();
                            String toAddress = value.path("to_address").asText();
                            long sunAmount = value.path("amount").asLong();

                            BigDecimal amount = BigDecimal.valueOf(sunAmount)
                                    .divide(BigDecimal.valueOf(1_000_000), 6, RoundingMode.HALF_UP);

                            if (amount.compareTo(BigDecimal.ZERO) > 0) {
                                detected.add(DetectedTransactionDto.builder()
                                        .txHash(txID)
                                        .blockchain("TRON")
                                        .currency("TRX")
                                        .amount(amount)
                                        .senderAddress(ownerAddress)
                                        .destinationAddress(toAddress)
                                        .blockNumber(blockNumber)
                                        .blockHash(blockHash)
                                        .isSuccess(true)
                                        .build());
                            }
                        }
                        // 2. TRC-20 Smart Contract Trigger (USDT TRC-20)
                        else if ("TriggerSmartContract".equals(type)) {
                            String ownerAddress = value.path("owner_address").asText();
                            String data = value.path("data").asText();

                            if (data.startsWith("a9059cbb") && data.length() >= 72) {
                                String destHex = data.substring(32, 72);
                                String amountHex = data.substring(72);
                                if (!amountHex.isEmpty()) {
                                    BigInteger raw = new BigInteger(amountHex, 16);
                                    BigDecimal amount = new BigDecimal(raw)
                                            .divide(BigDecimal.valueOf(1_000_000), 6, RoundingMode.HALF_UP);

                                    detected.add(DetectedTransactionDto.builder()
                                            .txHash(txID)
                                            .blockchain("TRON")
                                            .currency("USDT")
                                            .amount(amount)
                                            .senderAddress(ownerAddress)
                                            .destinationAddress(destHex)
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
        } catch (Exception e) {
            log.error("Failed to scan Tron block {}: {}", blockNumber, e.getMessage());
        }

        return detected;
    }
}
