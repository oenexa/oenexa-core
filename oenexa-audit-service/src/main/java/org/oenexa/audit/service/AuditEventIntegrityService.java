package org.oenexa.audit.service;

import org.oenexa.common.util.CryptoUtils;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Provides quantum-safe SHA3-256 cryptographic hash-chaining for immutable audit logs.
 */
@Service
public class AuditEventIntegrityService {

    public static final String GENESIS_AUDIT_HASH = "0".repeat(64);

    public record AuditChainEntry(
            String eventId,
            String actorId,
            String action,
            String resource,
            String timestampIso,
            String entryHash
    ) {}

    public String computeAuditHash(String previousHash, AuditChainEntry entry) {
        if (entry == null) {
            throw new IllegalArgumentException("AuditChainEntry is required");
        }
        String prev = (previousHash == null || previousHash.isBlank()) ? GENESIS_AUDIT_HASH : previousHash.trim();
        String canonical = prev + "|"
                + safe(entry.eventId()) + "|"
                + safe(entry.actorId()) + "|"
                + safe(entry.action()) + "|"
                + safe(entry.resource()) + "|"
                + safe(entry.timestampIso());
        return CryptoUtils.sha3_256(canonical);
    }

    public boolean verifyAuditChain(List<AuditChainEntry> orderedEntries) {
        if (orderedEntries == null || orderedEntries.isEmpty()) {
            return true;
        }
        String prev = GENESIS_AUDIT_HASH;
        for (AuditChainEntry entry : orderedEntries) {
            String computed = computeAuditHash(prev, entry);
            if (!CryptoUtils.constantTimeEquals(computed, entry.entryHash())) {
                return false;
            }
            prev = computed;
        }
        return true;
    }

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }
}
