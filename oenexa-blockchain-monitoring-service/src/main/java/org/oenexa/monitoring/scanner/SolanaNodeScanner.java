package org.oenexa.monitoring.scanner;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.IntNode;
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
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
@Slf4j
public class SolanaNodeScanner implements BlockchainNodeScanner {

    private static final int SLOT_SKIPPED_ERROR = -32007;
    private static final int SOL_DECIMALS = 9;
    private static final Pattern BASE58_ADDRESS = Pattern.compile("[1-9A-HJ-NP-Za-km-z]{32,44}");
    private static final Pattern BASE58_SIGNATURE = Pattern.compile("[1-9A-HJ-NP-Za-km-z]{64,88}");
    private static final Pattern UNSIGNED_DIGITS = Pattern.compile("[0-9]{1,20}");

    private record SplMintMeta(String currency, int decimals) {}

    private static final Map<String, SplMintMeta> KNOWN_SPL_MINTS = Map.of(
            "Es9vMFrzaCERmJfrF4H2FYD4KCoNkY11McCe8BenwNYB", new SplMintMeta("USDT", 6),
            "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v", new SplMintMeta("USDC", 6)
    );

    private final RpcClientProvider rpcClient;

    @Override
    public ChainType getChainType() {
        return ChainType.SOLANA;
    }

    @Override
    public boolean supports(String blockchain) {
        return blockchain != null && "SOLANA".equalsIgnoreCase(blockchain.trim());
    }

    @Override
    public Long getLatestBlockNumber(String rpcUrl) {
        JsonNode response = rpcClient.executeJsonRpc(rpcUrl, "getSlot", List.of(Map.of("commitment", "finalized")));
        Long slot = parseNonNegativeLong(extractResult(response));
        if (slot == null) {
            log.warn("event=SOLANA_SLOT_UNAVAILABLE");
        }
        return slot;
    }

    @Override
    public List<DetectedTransactionDto> scanBlock(String blockchain, String rpcUrl, Long blockNumber) {
        if (!supports(blockchain) || blockNumber == null || blockNumber < 0) {
            throw new IllegalArgumentException("Expected SOLANA network and non-negative slot");
        }

        Map<String, Object> config = Map.of(
                "encoding", "jsonParsed",
                "maxSupportedTransactionVersion", 0,
                "transactionDetails", "full",
                "commitment", "finalized",
                "rewards", false
        );
        JsonNode response = rpcClient.executeJsonRpc(rpcUrl, "getBlock", List.of(blockNumber, config));
        if (response == null) {
            throw invalidBlock(blockNumber);
        }
        if (response.hasNonNull("error")) {
            if (!response.hasNonNull("result")
                    && response.path("error").path("code").equals(IntNode.valueOf(SLOT_SKIPPED_ERROR))
                    && isConfirmedSkippedSlot(rpcUrl, blockNumber)) {
                return List.of();
            }
            throw invalidBlock(blockNumber);
        }

        JsonNode blockNode = response.get("result");
        if (blockNode == null || !blockNode.isObject()
                || !isMatch(blockNode.get("blockhash"), BASE58_ADDRESS)) {
            throw invalidBlock(blockNumber);
        }
        JsonNode transactions = blockNode.get("transactions");
        if (transactions == null || !transactions.isArray()) {
            throw invalidBlock(blockNumber);
        }

        String blockHash = blockNode.get("blockhash").textValue();
        Set<String> seenSignatures = new HashSet<>();
        List<DetectedTransactionDto> detected = new ArrayList<>();

        for (JsonNode item : transactions) {
            if (!item.isObject()) {
                throw invalidBlock(blockNumber);
            }
            JsonNode meta = item.get("meta");
            JsonNode tx = item.get("transaction");
            if (meta == null || !meta.isObject() || !meta.has("err")
                    || tx == null || !tx.isObject()) {
                throw invalidBlock(blockNumber);
            }

            JsonNode sigs = tx.get("signatures");
            JsonNode instructions = tx.path("message").get("instructions");
            if (sigs == null || !sigs.isArray() || sigs.isEmpty()
                    || !isMatch(sigs.get(0), BASE58_SIGNATURE)
                    || !seenSignatures.add(sigs.get(0).textValue())
                    || instructions == null || !instructions.isArray()) {
                throw invalidBlock(blockNumber);
            }

            if (!meta.get("err").isNull()) {
                continue;
            }

            String signature = sigs.get(0).textValue();
            for (JsonNode ix : instructions) {
                if (!ix.isObject()) {
                    throw invalidBlock(blockNumber);
                }
                String program = ix.path("program").asText("");
                JsonNode parsed = ix.path("parsed");
                String type = parsed.path("type").asText("");
                JsonNode info = parsed.path("info");

                if ("system".equals(program) && "transfer".equals(type)) {
                    JsonNode source = info.get("source");
                    JsonNode destination = info.get("destination");
                    BigInteger lamports = parseUnsignedLong(info.get("lamports"));
                    if (!isMatch(source, BASE58_ADDRESS) || !isMatch(destination, BASE58_ADDRESS) || lamports == null) {
                        throw invalidBlock(blockNumber);
                    }
                    if (lamports.signum() > 0) {
                        detected.add(DetectedTransactionDto.builder()
                                .txHash(signature)
                                .blockchain("SOLANA")
                                .currency("SOL")
                                .amount(new BigDecimal(lamports, SOL_DECIMALS))
                                .senderAddress(source.textValue())
                                .destinationAddress(destination.textValue())
                                .blockNumber(blockNumber)
                                .blockHash(blockHash)
                                .isSuccess(true)
                                .build());
                    }
                } else if ("spl-token".equals(program) && "transferChecked".equals(type)) {
                    SplMintMeta mintMeta = KNOWN_SPL_MINTS.get(info.path("mint").asText(""));
                    if (mintMeta == null) {
                        continue;
                    }
                    JsonNode source = info.get("source");
                    JsonNode destination = info.get("destination");
                    JsonNode tokenAmount = info.get("tokenAmount");
                    BigInteger raw = parseUnsignedLongString(tokenAmount != null ? tokenAmount.get("amount") : null);
                    JsonNode decimalsNode = tokenAmount != null ? tokenAmount.get("decimals") : null;
                    if (!isMatch(source, BASE58_ADDRESS) || !isMatch(destination, BASE58_ADDRESS)
                            || raw == null
                            || decimalsNode == null || !decimalsNode.isIntegralNumber()
                            || decimalsNode.intValue() != mintMeta.decimals()) {
                        throw invalidBlock(blockNumber);
                    }
                    if (raw.signum() > 0) {
                        detected.add(DetectedTransactionDto.builder()
                                .txHash(signature)
                                .blockchain("SOLANA")
                                .currency(mintMeta.currency())
                                .amount(new BigDecimal(raw, mintMeta.decimals()))
                                .senderAddress(source.textValue())
                                .destinationAddress(destination.textValue())
                                .blockNumber(blockNumber)
                                .blockHash(blockHash)
                                .isSuccess(true)
                                .build());
                    }
                }
            }
        }

        return detected;
    }

    private boolean isConfirmedSkippedSlot(String rpcUrl, long skippedSlot) {
        JsonNode nextSlots = extractResult(rpcClient.executeJsonRpc(
                rpcUrl, "getBlocksWithLimit", List.of(skippedSlot + 1, 1, Map.of("commitment", "finalized"))));
        if (nextSlots == null || !nextSlots.isArray() || nextSlots.isEmpty()) {
            return false;
        }
        Long nextSlot = parseNonNegativeLong(nextSlots.get(0));
        if (nextSlot == null || nextSlot <= skippedSlot) {
            return false;
        }
        JsonNode nextBlock = extractResult(rpcClient.executeJsonRpc(
                rpcUrl, "getBlock", List.of(nextSlot, Map.of(
                        "transactionDetails", "none", "rewards", false, "commitment", "finalized"))));
        Long parentSlot = nextBlock != null && nextBlock.isObject()
                ? parseNonNegativeLong(nextBlock.get("parentSlot"))
                : null;
        return parentSlot != null && parentSlot < skippedSlot;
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

    private static BigInteger parseUnsignedLong(JsonNode node) {
        if (node == null || !node.isIntegralNumber()) {
            return null;
        }
        BigInteger value = node.bigIntegerValue();
        return value.signum() >= 0 && value.bitLength() <= Long.SIZE ? value : null;
    }

    private static BigInteger parseUnsignedLongString(JsonNode node) {
        if (!isMatch(node, UNSIGNED_DIGITS)) {
            return null;
        }
        BigInteger value = new BigInteger(node.textValue());
        return value.bitLength() <= Long.SIZE ? value : null;
    }

    private static boolean isMatch(JsonNode node, Pattern pattern) {
        return node != null && node.isTextual() && pattern.matcher(node.textValue()).matches();
    }

    private static IllegalStateException invalidBlock(long slot) {
        log.warn("event=SOLANA_BLOCK_REJECTED slot={}", slot);
        return new IllegalStateException("Missing or invalid Solana block at slot " + slot);
    }
}
