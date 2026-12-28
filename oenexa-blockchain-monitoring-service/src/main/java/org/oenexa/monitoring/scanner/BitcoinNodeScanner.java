package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.entity.ChainType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
@Slf4j
public class BitcoinNodeScanner implements BlockchainNodeScanner {

    private static final int BTC_DECIMALS = 8;
    private static final BigDecimal MAX_BTC_SUPPLY = new BigDecimal("21000000");
    private static final Pattern HEX_64 = Pattern.compile("[0-9a-f]{64}");

    private final RpcClientProvider rpcClient;

    @Override
    public ChainType getChainType() {
        return ChainType.UTXO;
    }

    @Override
    public boolean supports(String blockchain) {
        if (blockchain == null) return false;
        String b = blockchain.trim().toUpperCase(Locale.ROOT);
        return "BITCOIN".equals(b) || "BITCOIN_LEGACY".equals(b);
    }

    @Override
    public Long getLatestBlockNumber(String rpcUrl) {
        Long height = parseNonNegativeLong(extractResult(rpcClient.executeJsonRpc(rpcUrl, "getblockcount", List.of())));
        if (height == null) {
            log.warn("event=BTC_HEIGHT_UNAVAILABLE");
        }
        return height;
    }

    @Override
    public List<DetectedTransactionDto> scanBlock(String blockchain, String rpcUrl, Long blockNumber) {
        if (!supports(blockchain) || blockNumber == null || blockNumber < 0) {
            throw new IllegalArgumentException("Expected a supported Bitcoin network and non-negative block height");
        }

        String normalizedChain = blockchain.trim().toUpperCase(Locale.ROOT);
        JsonNode hashNode = extractResult(rpcClient.executeJsonRpc(rpcUrl, "getblockhash", List.of(blockNumber)));
        if (hashNode == null || !hashNode.isTextual() || !HEX_64.matcher(hashNode.textValue()).matches()) {
            throw invalidBlock(blockNumber);
        }
        String blockHash = hashNode.textValue();

        JsonNode blockNode = extractResult(rpcClient.executeJsonRpc(rpcUrl, "getblock", List.of(blockHash, 2)));
        if (blockNode == null || !blockNode.isObject()
                || !blockNumber.equals(parseNonNegativeLong(blockNode.get("height")))
                || !blockHash.equals(blockNode.path("hash").textValue())) {
            throw invalidBlock(blockNumber);
        }

        JsonNode txList = blockNode.get("tx");
        JsonNode nTx = blockNode.get("nTx");
        if (txList == null || !txList.isArray()
                || nTx == null || !nTx.isIntegralNumber() || !nTx.canConvertToInt() || nTx.intValue() != txList.size()) {
            throw invalidBlock(blockNumber);
        }

        Set<String> seenTxIds = new HashSet<>();
        List<DetectedTransactionDto> detected = new ArrayList<>();
        for (JsonNode tx : txList) {
            JsonNode txidNode = tx.get("txid");
            JsonNode vouts = tx.get("vout");
            if (!tx.isObject() || txidNode == null || !txidNode.isTextual()
                    || !HEX_64.matcher(txidNode.textValue()).matches()
                    || !seenTxIds.add(txidNode.textValue())
                    || vouts == null || !vouts.isArray()) {
                throw invalidBlock(blockNumber);
            }

            String txid = txidNode.textValue();
            Map<String, BigDecimal> totalsByDestination = new LinkedHashMap<>();
            for (JsonNode vout : vouts) {
                if (!vout.isObject()) {
                    throw invalidBlock(blockNumber);
                }
                BigDecimal val = parseBtcAmount(vout.get("value"));
                JsonNode scriptPubKey = vout.get("scriptPubKey");
                if (val == null || scriptPubKey == null || !scriptPubKey.isObject()) {
                    throw invalidBlock(blockNumber);
                }
                if (val.signum() == 0) {
                    continue;
                }
                String destAddress = extractSingleAddress(scriptPubKey);
                if (destAddress != null) {
                    totalsByDestination.merge(destAddress, val, BigDecimal::add);
                }
            }

            for (Map.Entry<String, BigDecimal> entry : totalsByDestination.entrySet()) {
                BigDecimal total = entry.getValue();
                if (total.compareTo(MAX_BTC_SUPPLY) > 0) {
                    throw invalidBlock(blockNumber);
                }
                detected.add(DetectedTransactionDto.builder()
                        .txHash(txid)
                        .blockchain(normalizedChain)
                        .currency("BTC")
                        .amount(total.setScale(BTC_DECIMALS, RoundingMode.UNNECESSARY))
                        .destinationAddress(entry.getKey())
                        .blockNumber(blockNumber)
                        .blockHash(blockHash)
                        .isSuccess(true)
                        .build());
            }
        }
        return detected;
    }

    private static JsonNode extractResult(JsonNode response) {
        return response == null || response.hasNonNull("error") ? null : response.get("result");
    }

    private static Long parseNonNegativeLong(JsonNode node) {
        if (node != null && node.isIntegralNumber() && node.canConvertToLong() && node.longValue() >= 0) {
            return node.longValue();
        }
        return null;
    }

    private static BigDecimal parseBtcAmount(JsonNode node) {
        if (node == null || !node.isNumber()) {
            return null;
        }
        BigDecimal value = node.decimalValue();
        if (value.signum() < 0 || value.compareTo(MAX_BTC_SUPPLY) > 0 || value.stripTrailingZeros().scale() > BTC_DECIMALS) {
            return null;
        }
        return value;
    }

    private static String extractSingleAddress(JsonNode scriptPubKey) {
        JsonNode direct = scriptPubKey.get("address");
        if (direct != null && direct.isTextual() && !direct.textValue().isBlank()) {
            return direct.textValue().trim();
        }
        JsonNode addresses = scriptPubKey.get("addresses");
        if (addresses != null && addresses.isArray() && addresses.size() == 1
                && addresses.get(0).isTextual() && !addresses.get(0).textValue().isBlank()) {
            return addresses.get(0).textValue().trim();
        }
        return null;
    }

    private static IllegalStateException invalidBlock(long height) {
        log.warn("event=BTC_BLOCK_REJECTED height={}", height);
        return new IllegalStateException("Missing or invalid Bitcoin block at height " + height);
    }
}
