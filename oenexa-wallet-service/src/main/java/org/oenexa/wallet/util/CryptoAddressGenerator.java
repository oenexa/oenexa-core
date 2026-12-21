package org.oenexa.wallet.util;

import org.oenexa.security.pqc.PqcWalletAddressVerifier;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;
import java.util.UUID;

/**
 * Cryptographic address derivation, validation, and tag facade backed by the
 * {@link AddressFormat} strategy registry.
 *
 * <p>Native ONXC addresses are fail-closed: they must be derived from an ML-DSA-65
 * public key via {@link #deriveOenexaNativeAddress(String)} and bound with proof of possession.
 */
public final class CryptoAddressGenerator {

    private static final String SALT_ENV_VAR = "OENEXA_ADDRESS_DERIVATION_SALT";
    private static final String DEFAULT_LOCAL_SALT = "OENEXA_LOCAL_DEV_SALT";

    private CryptoAddressGenerator() {
    }

    public static String generateAddress(Long userId, String currency, String blockchain) {
        String curr = currency != null ? currency.trim().toUpperCase(Locale.ROOT) : "ETH";
        String chain = blockchain != null ? blockchain.trim().toUpperCase(Locale.ROOT) : "ETHEREUM";
        AddressFormat format = AddressFormat.resolve(curr, chain);
        if (format == AddressFormat.OENEXA_PQC) {
            throw new IllegalStateException(
                    "ONXC native addresses must be derived from an ML-DSA-65 public key and bound with proof of possession");
        }
        String salt = resolveDerivationSalt();
        String input = String.format("OENEXA:ADDR:USER=%d:CURR=%s:CHAIN=%s:SALT=%s",
                userId, curr, chain, salt);
        byte[] hash = sha256(input.getBytes(StandardCharsets.UTF_8));
        return format.encodeFromHash(hash);
    }

    /**
     * Derives the canonical ONXC address from the raw ML-DSA-65 public key emitted by the
     * ONXC wallet. Callers must separately verify proof of private-key control before storing it.
     */
    public static String deriveOenexaNativeAddress(String mlDsa65PublicKeyHex) {
        return PqcWalletAddressVerifier.deriveCanonicalAddress(mlDsa65PublicKeyHex);
    }

    public static boolean isOenexaNativeNetwork(String currency, String blockchain) {
        return AddressFormat.resolve(currency, blockchain) == AddressFormat.OENEXA_PQC;
    }

    public static String generateAddressTag(Long userId, String blockchain) {
        if (!AddressFormat.requiresAddressTag(blockchain)) {
            return null;
        }
        long hashVal = Math.abs((long) (userId != null ? userId.hashCode() : 1) * 31 + blockchain.hashCode());
        return String.format("%06d", hashVal % 900000 + 100000);
    }

    public static boolean isValidAddress(String address, String blockchain) {
        if (address == null || address.isBlank() || blockchain == null || blockchain.isBlank()) {
            return false;
        }
        return AddressFormat.resolve(null, blockchain).isValid(address.trim());
    }

    public static String generateTxHash(String prefix) {
        String p = (prefix != null && !prefix.isBlank()) ? prefix : "0x";
        String uuid = UUID.randomUUID().toString().replace("-", "")
                + UUID.randomUUID().toString().replace("-", "");
        return p + uuid.substring(0, 64);
    }

    private static String resolveDerivationSalt() {
        String configured = System.getProperty(SALT_ENV_VAR);
        if (configured == null || configured.isBlank()) {
            configured = System.getenv(SALT_ENV_VAR);
        }
        return (configured != null && !configured.isBlank()) ? configured : DEFAULT_LOCAL_SALT;
    }

    private static byte[] sha256(byte[] data) {
        return digest(data, "SHA-256");
    }

    static byte[] digest(byte[] data, String algorithm) {
        try {
            MessageDigest digest = MessageDigest.getInstance(algorithm);
            return digest.digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Digest algorithm unavailable: " + algorithm, e);
        }
    }
}
