package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.entity.ChainType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
@Slf4j
public class TronNodeScanner implements BlockchainNodeScanner {

    private static final int TRX_DECIMALS = 6;
    private static final Pattern HEX_64 = Pattern.compile("[0-9a-f]{64}");
    private static final Pattern TRON_ADDRESS = Pattern.compile("(?:41[0-9a-fA-F]{40}|T[1-9A-HJ-NP-Za-km-z]{33})");

    private final RpcClientProvider rpcClient;
    private final ObjectMapper objectMapper = new ObjectMapper()
            .enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
            .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);

    @Override
    public ChainType getChainType() {
        return ChainType.TRON;
    }

    @Override
    public boolean supports(String blockchain) {
        return blockchain != null && "TRON".equalsIgnoreCase(blockchain.trim());
    }

    @Override
    public Long getLatestBlockNumber(String rpcUrl) {
        JsonNode node = parseStrictJson(rpcClient.executeHttpGet(rpcUrl + "/wallet/getnowblock"));
        Long height = node != null && node.isObject()
                ? parseNonNegativeLong(node.path("block_header").path("raw_data").get("number"))
                : null;
        if (height == null) {
            log.warn("event=TRON_HEIGHT_UNAVAILABLE");
        }
        return height;
    }

    @Override
    public List<DetectedTransactionDto> scanBlock(String blockchain, String rpcUrl, Long blockNumber) {
        if (!supports(blockchain) || blockNumber == null || blockNumber < 0) {
            throw new IllegalArgumentException("Expected TRON network and non-negative block height");
        }

        JsonNode payload = rpcClient.executeJsonRpc(rpcUrl, "wallet/getblockbynum", List.of(blockNumber));
        if (payload == null) {
            payload = parseStrictJson(rpcClient.executeHttpGet(rpcUrl + "/wallet/getblockbynum?num=" + blockNumber));
        }
        if (payload == null || !payload.isObject()
                || !isMatch(payload.get("blockID"), HEX_64)
                || !blockNumber.equals(parseNonNegativeLong(payload.path("block_header").path("raw_data").get("number")))) {
            throw invalidBlock(blockNumber);
        }

        JsonNode transactions = payload.get("transactions");
        if (transactions == null) {
            return List.of();
        }
        if (!transactions.isArray()) {
            throw invalidBlock(blockNumber);
        }

        String blockHash = payload.get("blockID").textValue();
        Set<String> seenTxIds = new HashSet<>();
        List<DetectedTransactionDto> detected = new ArrayList<>();

        for (JsonNode tx : transactions) {
            if (!tx.isObject() || !isMatch(tx.get("txID"), HEX_64) || !seenTxIds.add(tx.get("txID").textValue())) {
                throw invalidBlock(blockNumber);
            }
            JsonNode ret = tx.get("ret");
            if (ret == null || !ret.isArray() || ret.isEmpty() || !ret.get(0).path("contractRet").isTextual()) {
                throw invalidBlock(blockNumber);
            }
            if (!"SUCCESS".equals(ret.get(0).get("contractRet").textValue())) {
                continue;
            }

            JsonNode contractArray = tx.path("raw_data").get("contract");
            if (contractArray == null || !contractArray.isArray() || contractArray.isEmpty()) {
                throw invalidBlock(blockNumber);
            }

            JsonNode contract = contractArray.get(0);
            String type = contract.path("type").asText("");
            if (!"TransferContract".equals(type)) {
                continue;
            }

            JsonNode value = contract.path("parameter").path("value");
            JsonNode ownerAddress = value.get("owner_address");
            JsonNode toAddress = value.get("to_address");
            BigInteger sunAmount = parseUnsignedLong(value.get("amount"));
            if (!isMatch(ownerAddress, TRON_ADDRESS) || !isMatch(toAddress, TRON_ADDRESS) || sunAmount == null) {
                throw invalidBlock(blockNumber);
            }

            if (sunAmount.signum() > 0) {
                detected.add(DetectedTransactionDto.builder()
                        .txHash(tx.get("txID").textValue())
                        .blockchain("TRON")
                        .currency("TRX")
                        .amount(new BigDecimal(sunAmount, TRX_DECIMALS))
                        .senderAddress(ownerAddress.textValue())
                        .destinationAddress(toAddress.textValue())
                        .blockNumber(blockNumber)
                        .blockHash(blockHash)
                        .isSuccess(true)
                        .build());
            }
        }

        return detected;
    }

    private JsonNode parseStrictJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readValue(raw, JsonNode.class);
        } catch (Exception e) {
            log.debug("event=TRON_JSON_PARSE_FAILED reason={}", e.getClass().getSimpleName());
            return null;
        }
    }

    private static Long parseNonNegativeLong(JsonNode node) {
        if (node != null && node.isIntegralNumber() && node.canConvertToLong() && node.longValue() >= 0) {
            return node.longValue();
        }
        return null;
    }

    private static BigInteger parseUnsignedLong(JsonNode node) {
        if (node == null || !node.isIntegralNumber()) {
            return null;
        }
        BigInteger value = node.bigIntegerValue();
        return value.signum() >= 0 && value.bitLength() <= Long.SIZE ? value : null;
    }

    private static boolean isMatch(JsonNode node, Pattern pattern) {
        return node != null && node.isTextual() && pattern.matcher(node.textValue()).matches();
    }

    private static IllegalStateException invalidBlock(long height) {
        log.warn("event=TRON_BLOCK_REJECTED height={}", height);
        return new IllegalStateException("Missing or invalid TRON block at height " + height);
    }
}
