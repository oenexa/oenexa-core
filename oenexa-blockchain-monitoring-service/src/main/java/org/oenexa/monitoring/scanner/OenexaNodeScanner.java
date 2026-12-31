package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.entity.ChainType;
import org.oenexa.security.pqc.NativeSettlementPolicy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.regex.Pattern;
import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OenexaNodeScanner implements BlockchainNodeScanner {

    private final RpcClientProvider rpcClient;

    private static final int TRANSFER = 1;
    private static final int METHOD_NOT_FOUND = -32601;
    private static final int ONXC_DECIMALS = 9;
    private static final Pattern HASH = Pattern.compile("[a-f0-9]{64}");
    private static final Pattern PREFIXED_HASH = Pattern.compile("0x[a-f0-9]{64}");

    @Override
    public ChainType getChainType() {
        return ChainType.OENEXA_PQC;
    }

    @Override
    public boolean supports(String blockchain) {
        return NativeSettlementPolicy.isNativeNetwork(blockchain);
    }

    @Override
    public Long getLatestBlockNumber(String rpcUrl) {
        JsonNode height = result(rpcUrl, "onxc_blockHeight", List.of(), "eth_blockNumber", List.of());
        Long parsed = parseHeight(height);
        if (parsed == null || parsed == 0) {
            log.warn("event=ONXC_HEIGHT_UNAVAILABLE");
            return null;
        }
        // Both Oenexa RPC names return the block count including genesis.
        return parsed - 1;
    }

    private JsonNode result(String url, String method, List<?> params, String alias, List<?> aliasParams) {
        JsonNode response = rpcClient.executeJsonRpc(url, method, params);
        if (response != null && !response.has("result")
                && response.path("error").path("code").equals(com.fasterxml.jackson.databind.node.IntNode.valueOf(METHOD_NOT_FOUND))) {
            response = rpcClient.executeJsonRpc(url, alias, aliasParams);
        }
        return response == null || response.hasNonNull("error") ? null : response.get("result");
    }

    @Override
    public List<DetectedTransactionDto> scanBlock(String blockchain, String rpcUrl, Long blockNumber) {
        if (!supports(blockchain) || blockNumber == null || blockNumber < 0) {
            throw new IllegalArgumentException("Expected a native network and non-negative block height");
        }
        JsonNode block = result(rpcUrl, "onxc_blockByHeight", List.of(blockNumber),
                "eth_getBlockByNumber", List.of("0x" + Long.toHexString(blockNumber), true));
        if (block == null || !blockNumber.equals(parseHeight(block.path("height")))
                || !HASH.matcher(block.path("hash").asText()).matches()) {
            throw invalidBlock(blockNumber);
        }
        JsonNode count = block.path("tx_count");
        JsonNode transactions = block.path("transactions");
        if (!count.isIntegralNumber() || !count.canConvertToInt() || count.intValue() != transactions.size()) {
            throw invalidBlock(blockNumber);
        }
        // Go omits the array on empty blocks.
        if (transactions.isMissingNode()) return List.of();
        if (!transactions.isArray()) throw invalidBlock(blockNumber);

        var hashes = new HashSet<String>();
        var observations = new ArrayList<DetectedTransactionDto>();
        for (JsonNode tx : transactions) {
            String hash = tx.path("hash").asText();
            String from = tx.path("from").asText();
            String to = tx.path("to").asText();
            JsonNode amount = tx.path("amount");
            JsonNode type = tx.path("type");
            if (!PREFIXED_HASH.matcher(hash).matches() || !hashes.add(hash)
                    || !PREFIXED_HASH.matcher(from).matches() || !PREFIXED_HASH.matcher(to).matches()
                    || !type.isIntegralNumber() || type.bigIntegerValue().signum() < 0 || type.bigIntegerValue().bitLength() > 8
                    || !amount.isIntegralNumber() || amount.bigIntegerValue().signum() < 0
                    || amount.bigIntegerValue().bitLength() > Long.SIZE) {
                throw invalidBlock(blockNumber);
            }
            if (type.intValue() != TRANSFER || amount.bigIntegerValue().signum() == 0) continue;
            // Block inclusion alone supplies no execution receipt.
            observations.add(DetectedTransactionDto.builder()
                    .txHash(hash).blockchain("OENEXA").currency("ONXC")
                    .amount(new BigDecimal(amount.bigIntegerValue(), ONXC_DECIMALS))
                    .senderAddress(from).destinationAddress(to)
                    .blockNumber(blockNumber).blockHash(block.get("hash").textValue())
                    .isSuccess(false).build());
        }
        return observations;
    }

    private static IllegalStateException invalidBlock(long height) {
        log.warn("event=ONXC_BLOCK_REJECTED height={}", height);
        return new IllegalStateException("Missing or invalid ONXC block at height " + height);
    }

    private static Long parseHeight(JsonNode node) {
        if (node == null) return null;
        if (node.isIntegralNumber() && node.canConvertToLong() && node.longValue() >= 0) return node.longValue();
        String text = node.asText();
        if (node.isTextual() && text.matches("0[xX][0-9a-fA-F]{1,16}|[0-9]{1,19}")) {
            try {
                return text.regionMatches(true, 0, "0x", 0, 2)
                        ? Long.parseLong(text.substring(2), 16) : Long.parseLong(text);
            } catch (NumberFormatException overflow) {
                return null;
            }
        }
        return null;
    }
}
