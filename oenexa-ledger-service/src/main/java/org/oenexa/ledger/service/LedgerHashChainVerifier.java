package org.oenexa.ledger.service;

import org.oenexa.common.util.CryptoUtils;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

/**
 * Quantum-safe SHA3-256 cryptographic hash-chain builder and verifier for immutable
 * double-entry ledger records. Guarantees tamper-evident auditability across journal entries.
 */
@Service
public class LedgerHashChainVerifier {

    public static final String GENESIS_HASH = "0".repeat(64);
    private static final HexFormat HEX = HexFormat.of();

    public record HashableLedgerRecord(
            String journalId,
            String accountCode,
            String entryType,
            String currency,
            BigDecimal amount,
            String expectedHash
    ) {}

    public record ChainVerificationResult(
            boolean valid,
            int verifiedCount,
            String terminalHash,
            int brokenAtIndex
    ) {}

    public String computeEntryHash(String previousHash, HashableLedgerRecord record) {
        if (record == null) {
            throw new IllegalArgumentException("HashableLedgerRecord is required");
        }
        String prev = (previousHash == null || previousHash.isBlank()) ? GENESIS_HASH : previousHash.trim();
        String canonical = prev + "|"
                + safe(record.journalId()) + "|"
                + safe(record.accountCode()) + "|"
                + safe(record.entryType()) + "|"
                + safe(record.currency()) + "|"
                + (record.amount() != null ? record.amount().stripTrailingZeros().toPlainString() : "0");
        return sha3Hex(canonical);
    }

    public ChainVerificationResult verifyChain(List<HashableLedgerRecord> orderedRecords) {
        if (orderedRecords == null || orderedRecords.isEmpty()) {
            return new ChainVerificationResult(true, 0, GENESIS_HASH, -1);
        }
        String previousHash = GENESIS_HASH;
        for (int i = 0; i < orderedRecords.size(); i++) {
            HashableLedgerRecord rec = orderedRecords.get(i);
            String computed = computeEntryHash(previousHash, rec);
            if (rec.expectedHash() == null || !MessageDigest.isEqual(
                    computed.getBytes(StandardCharsets.UTF_8),
                    rec.expectedHash().trim().getBytes(StandardCharsets.UTF_8))) {
                return new ChainVerificationResult(false, i, previousHash, i);
            }
            previousHash = computed;
        }
        return new ChainVerificationResult(true, orderedRecords.size(), previousHash, -1);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }

    private static String sha3Hex(String payload) {
        return CryptoUtils.sha3_256(payload);
    }
}
