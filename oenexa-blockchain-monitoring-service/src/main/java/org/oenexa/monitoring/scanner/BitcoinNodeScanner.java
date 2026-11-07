package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.entity.ChainType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class BitcoinNodeScanner implements BlockchainNodeScanner {

    private final RpcClientProvider rpcClient;

    @Override
    public ChainType getChainType() {
        return ChainType.UTXO;
    }

    @Override
    public boolean supports(String blockchain) {
        if (blockchain == null) return false;
        String b = blockchain.trim().toUpperCase();
        return "BITCOIN".equals(b) || "BITCOIN_LEGACY".equals(b);
    }

    @Override
    public Long getLatestBlockNumber(String rpcUrl) {
        JsonNode res = rpcClient.executeJsonRpc(rpcUrl, "getblockcount", List.of());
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
            JsonNode hashRes = rpcClient.executeJsonRpc(rpcUrl, "getblockhash", List.of(blockNumber));
            if (hashRes == null || !hashRes.has("result")) return detected;
            String blockHash = hashRes.get("result").asText();

            JsonNode blockRes = rpcClient.executeJsonRpc(rpcUrl, "getblock", List.of(blockHash, 2));
            if (blockRes == null || !blockRes.has("result")) return detected;
            JsonNode blockNode = blockRes.get("result");

            JsonNode txList = blockNode.get("tx");
            if (txList != null && txList.isArray()) {
                for (JsonNode tx : txList) {
                    String txid = tx.path("txid").asText();
                    JsonNode vouts = tx.path("vout");
                    if (vouts.isArray()) {
                        for (JsonNode vout : vouts) {
                            BigDecimal val = new BigDecimal(vout.path("value").asText("0"));
                            if (val.compareTo(BigDecimal.ZERO) <= 0) continue;

                            JsonNode scriptPubKey = vout.path("scriptPubKey");
                            String destAddress = null;
                            if (scriptPubKey.has("address")) {
                                destAddress = scriptPubKey.get("address").asText();
                            } else if (scriptPubKey.has("addresses") && scriptPubKey.get("addresses").isArray() && scriptPubKey.get("addresses").size() > 0) {
                                destAddress = scriptPubKey.get("addresses").get(0).asText();
                            }

                            if (destAddress != null) {
                                detected.add(DetectedTransactionDto.builder()
                                        .txHash(txid)
                                        .blockchain(blockchain.toUpperCase())
                                        .currency("BTC")
                                        .amount(val)
                                        .destinationAddress(destAddress)
                                        .blockNumber(blockNumber)
                                        .blockHash(blockHash)
                                        .isSuccess(true)
                                        .build());
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.error("Failed to scan Bitcoin block {} on {}: {}", blockNumber, blockchain, e.getMessage());
        }
        return detected;
    }
}
