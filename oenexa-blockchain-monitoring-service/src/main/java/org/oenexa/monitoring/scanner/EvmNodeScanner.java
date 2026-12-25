package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.oenexa.common.catalog.CoinCatalog;
import org.oenexa.monitoring.dto.DetectedTransactionDto;
import org.oenexa.monitoring.entity.ChainType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
@Slf4j
public class EvmNodeScanner implements BlockchainNodeScanner {

    private static final int NATIVE_DECIMALS = 18;
    private static final BigInteger MAX_SIGNED_LONG = BigInteger.valueOf(Long.MAX_VALUE);
    private static final Pattern HEX_QUANTITY = Pattern.compile("0x(?:0|[1-9a-fA-F][0-9a-fA-F]*)");
    private static final Pattern HASH_32 = Pattern.compile("0x[0-9a-fA-F]{64}");
    private static final Pattern ADDRESS_20 = Pattern.compile("0x[0-9a-fA-F]{40}");
    private static final Pattern TOPIC_ADDRESS = Pattern.compile("0x0{24}([0-9a-fA-F]{40})");
    private static final Pattern HEX_DATA = Pattern.compile("0x(?:[0-9a-fA-F]{2})*");
    private static final String ERC20_TRANSFER_TOPIC =
            "0xddf252ad1be2c89b69c2b068fc378daa952ba7f163c4a11628f55a4df523b3ef";

    private static final Set<String> SUPPORTED_CHAINS = Set.of(
            "ETHEREUM", "BSC", "POLYGON", "ARBITRUM", "OPTIMISM", "BASE", "AVALANCHE"
    );

    // Chain-scoped binding for catalog contracts so a mainnet address cannot be credited on another EVM chain.
    private static final Map<String, Set<String>> CHAIN_CONTRACTS = Map.of(
            "ETHEREUM", Set.of(
                    "0xdac17f958d2ee523a2206206994597c13d831ec7",
                    "0xa0b86991c6218b36c1d19d4a2e9eb0ce3606eb48",
                    "0x514910771af9ca656af840dff83e8264ecf986ca"
            ),
            "BSC", Set.of("0x55d398326f99059ff775485246999027b3197955"),
            "POLYGON", Set.of(
                    "0xc2132d05d31c914a87c6611c10748aeb04b58e8f",
                    "0x3c499c542cef5e3811e1192ce70d8cc03d5c3359"
            ),
            "ARBITRUM", Set.of(
                    "0xaf88d065e77c8cc2239327c5edb3a432268e5831",
                    "0xf97f4df75117a78c1a5a0dbb814af92458539fb4"
            )
    );

    private static final Map<String, CoinCatalog.EvmContractMeta> CONTRACT_MAP = CoinCatalog.evmContractsMap();

    private final RpcClientProvider rpcClient;

    @Override
    public ChainType getChainType() {
        return ChainType.EVM;
    }

    @Override
    public boolean supports(String blockchain) {
        if (blockchain == null) return false;
        return SUPPORTED_CHAINS.contains(blockchain.trim().toUpperCase(Locale.ROOT));
    }

    @Override
    public Long getLatestBlockNumber(String rpcUrl) {
        Long height = parseHexLong(extractResult(rpcClient.executeJsonRpc(rpcUrl, "eth_blockNumber", List.of())));
        if (height == null) {
            log.warn("event=EVM_HEIGHT_UNAVAILABLE");
        }
        return height;
    }

    @Override
    public List<DetectedTransactionDto> scanBlock(String blockchain, String rpcUrl, Long blockNumber) {
        if (!supports(blockchain) || blockNumber == null || blockNumber < 0) {
            throw new IllegalArgumentException("Expected a supported EVM network and non-negative block height");
        }

        String chain = blockchain.trim().toUpperCase(Locale.ROOT);
        String hexBlock = "0x" + Long.toHexString(blockNumber);
        JsonNode blockNode = extractResult(rpcClient.executeJsonRpc(rpcUrl, "eth_getBlockByNumber", List.of(hexBlock, true)));
        if (blockNode == null || !blockNode.isObject()
                || !blockNumber.equals(parseHexLong(blockNode.get("number")))
                || !isMatch(blockNode.get("hash"), HASH_32)) {
            throw invalidBlock(chain, blockNumber);
        }

        JsonNode transactions = blockNode.get("transactions");
        if (transactions == null || !transactions.isArray()) {
            throw invalidBlock(chain, blockNumber);
        }

        String blockHash = blockNode.get("hash").textValue().toLowerCase(Locale.ROOT);
        String nativeSymbol = getNativeSymbol(chain);
        Set<String> seenTxHashes = new HashSet<>();
        List<DetectedTransactionDto> detected = new ArrayList<>();

        for (JsonNode tx : transactions) {
            if (!tx.isObject()
                    || !isMatch(tx.get("hash"), HASH_32)
                    || !isMatch(tx.get("from"), ADDRESS_20)) {
                throw invalidBlock(chain, blockNumber);
            }
            String txHash = tx.get("hash").textValue().toLowerCase(Locale.ROOT);
            if (!seenTxHashes.add(txHash)) {
                throw invalidBlock(chain, blockNumber);
            }
            String from = tx.get("from").textValue().toLowerCase(Locale.ROOT);

            JsonNode toNode = tx.get("to");
            String to = null;
            if (toNode != null && !toNode.isNull()) {
                if (!isMatch(toNode, ADDRESS_20)) {
                    throw invalidBlock(chain, blockNumber);
                }
                to = toNode.textValue().toLowerCase(Locale.ROOT);
            }

            BigInteger wei = parseUint256Quantity(tx.get("value"));
            JsonNode inputNode = tx.get("input");
            if (wei == null || (inputNode != null && !inputNode.isNull() && !isMatch(inputNode, HEX_DATA))) {
                throw invalidBlock(chain, blockNumber);
            }

            JsonNode receipt = extractResult(rpcClient.executeJsonRpc(rpcUrl, "eth_getTransactionReceipt", List.of(txHash)));
            if (!isValidReceipt(receipt, txHash, blockHash, blockNumber)) {
                throw invalidBlock(chain, blockNumber);
            }

            String status = receipt.get("status").textValue();
            if ("0x0".equals(status)) {
                continue;
            }

            if (to != null && wei.signum() > 0) {
                detected.add(DetectedTransactionDto.builder()
                        .txHash(txHash)
                        .blockchain(chain)
                        .currency(nativeSymbol)
                        .amount(new BigDecimal(wei, NATIVE_DECIMALS))
                        .senderAddress(from)
                        .destinationAddress(to)
                        .blockNumber(blockNumber)
                        .blockHash(blockHash)
                        .isSuccess(true)
                        .build());
            }

            collectVerifiedTokenTransfers(chain, blockNumber, blockHash, txHash, receipt.get("logs"), detected);
        }

        return detected;
    }

    private void collectVerifiedTokenTransfers(
            String chain,
            Long blockNumber,
            String blockHash,
            String txHash,
            JsonNode logs,
            List<DetectedTransactionDto> detected
    ) {
        Set<String> allowedContracts = CHAIN_CONTRACTS.getOrDefault(chain, Set.of());
        for (JsonNode entry : logs) {
            if (!entry.isObject() || !isMatch(entry.get("address"), ADDRESS_20)) {
                throw invalidBlock(chain, blockNumber);
            }
            if (entry.path("removed").asBoolean(false)) {
                continue;
            }
            String contractAddr = entry.get("address").textValue().toLowerCase(Locale.ROOT);
            if (!allowedContracts.contains(contractAddr)) {
                continue;
            }
            CoinCatalog.EvmContractMeta meta = CONTRACT_MAP.get(contractAddr);
            JsonNode topics = entry.get("topics");
            if (meta == null || topics == null || !topics.isArray() || topics.size() != 3
                    || !ERC20_TRANSFER_TOPIC.equalsIgnoreCase(topics.get(0).textValue())) {
                continue;
            }

            String tokenFrom = extractTopicAddress(topics.get(1));
            String tokenTo = extractTopicAddress(topics.get(2));
            JsonNode data = entry.get("data");
            if (tokenFrom == null || tokenTo == null || !isMatch(data, HASH_32)) {
                throw invalidBlock(chain, blockNumber);
            }

            BigInteger rawAmount = new BigInteger(data.textValue().substring(2), 16);
            if (rawAmount.signum() > 0) {
                detected.add(DetectedTransactionDto.builder()
                        .txHash(txHash)
                        .blockchain(chain)
                        .currency(meta.currency())
                        .amount(new BigDecimal(rawAmount, meta.decimals()))
                        .senderAddress(tokenFrom)
                        .destinationAddress(tokenTo)
                        .blockNumber(blockNumber)
                        .blockHash(blockHash)
                        .isSuccess(true)
                        .build());
            }
        }
    }

    private static boolean isValidReceipt(JsonNode receipt, String txHash, String blockHash, Long blockNumber) {
        if (receipt == null || !receipt.isObject()) {
            return false;
        }
        JsonNode receiptTx = receipt.get("transactionHash");
        JsonNode receiptBlockHash = receipt.get("blockHash");
        JsonNode status = receipt.get("status");
        JsonNode logs = receipt.get("logs");
        return receiptTx != null && txHash.equalsIgnoreCase(receiptTx.textValue())
                && receiptBlockHash != null && blockHash.equalsIgnoreCase(receiptBlockHash.textValue())
                && blockNumber.equals(parseHexLong(receipt.get("blockNumber")))
                && status != null && status.isTextual() && ("0x1".equals(status.textValue()) || "0x0".equals(status.textValue()))
                && logs != null && logs.isArray();
    }

    private static String extractTopicAddress(JsonNode node) {
        if (node == null || !node.isTextual()) {
            return null;
        }
        Matcher matcher = TOPIC_ADDRESS.matcher(node.textValue());
        return matcher.matches() ? "0x" + matcher.group(1).toLowerCase(Locale.ROOT) : null;
    }

    private static JsonNode extractResult(JsonNode response) {
        return response == null || response.hasNonNull("error") ? null : response.get("result");
    }

    private static Long parseHexLong(JsonNode node) {
        if (!isMatch(node, HEX_QUANTITY)) {
            return null;
        }
        BigInteger value = new BigInteger(node.textValue().substring(2), 16);
        return value.compareTo(MAX_SIGNED_LONG) <= 0 ? value.longValue() : null;
    }

    private static BigInteger parseUint256Quantity(JsonNode node) {
        if (!isMatch(node, HEX_QUANTITY)) {
            return null;
        }
        BigInteger value = new BigInteger(node.textValue().substring(2), 16);
        return value.bitLength() <= 256 ? value : null;
    }

    private static boolean isMatch(JsonNode node, Pattern pattern) {
        return node != null && node.isTextual() && pattern.matcher(node.textValue()).matches();
    }

    private static IllegalStateException invalidBlock(String chain, long height) {
        log.warn("event=EVM_BLOCK_REJECTED chain={} height={}", chain, height);
        return new IllegalStateException("Missing or invalid EVM block at height " + height);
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
