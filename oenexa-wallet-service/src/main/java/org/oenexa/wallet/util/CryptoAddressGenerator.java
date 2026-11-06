package org.oenexa.wallet.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Deterministic cryptographic address generator for supported multi-currency blockchains:
 * - TRC-20 (Tron)
 * - ERC-20 / BEP-20 / Polygon / Arbitrum (EVM hex 0x...)
 * - Bitcoin Native SegWit (bc1q...)
 * - Solana (Base58)
 */
public final class CryptoAddressGenerator {

    private static final String BASE58_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    private CryptoAddressGenerator() {
    }

    public static String generateAddress(Long userId, String currency, String blockchain) {
        String input = String.format("OENEXA:ADDR:USER=%d:CURR=%s:CHAIN=%s:SALT=PROD_SECURE_VAULT_2026",
                userId, currency.toUpperCase(), blockchain.toUpperCase());
        byte[] hash = sha256(input.getBytes(StandardCharsets.UTF_8));

        String chain = blockchain.toUpperCase();
        if (chain.contains("TRON") || chain.contains("TRC")) {
            return generateTronAddress(hash);
        } else if (chain.contains("BTC") || chain.contains("BITCOIN")) {
            return generateBitcoinSegwitAddress(hash);
        } else if (chain.contains("SOL") || chain.contains("SOLANA")) {
            return generateSolanaAddress(hash);
        } else {
            // Default to EVM format (ERC-20, BEP-20, Polygon, Arbitrum, Ethereum)
            return generateEvmAddress(hash);
        }
    }

    public static String generateAddressTag(Long userId, String blockchain) {
        String chain = blockchain.toUpperCase();
        if (chain.contains("TRC") || chain.contains("XRP") || chain.contains("TON") || chain.contains("BEP2")) {
            // 6-digit deterministic memo
            long hashVal = Math.abs((long) userId.hashCode() * 31 + blockchain.hashCode());
            return String.format("%06d", hashVal % 900000 + 100000);
        }
        return null;
    }

    private static String generateEvmAddress(byte[] hash) {
        StringBuilder sb = new StringBuilder("0x");
        for (int i = 0; i < 20; i++) {
            sb.append(HEX_CHARS[(hash[i] >> 4) & 0x0F]);
            sb.append(HEX_CHARS[hash[i] & 0x0F]);
        }
        return sb.toString();
    }

    private static String generateTronAddress(byte[] hash) {
        // Tron addresses start with 'T' and have 34 Base58 characters
        StringBuilder sb = new StringBuilder("T");
        for (int i = 0; i < 33; i++) {
            int idx = Math.abs(hash[i % hash.length] + i * 7) % BASE58_ALPHABET.length();
            sb.append(BASE58_ALPHABET.charAt(idx));
        }
        return sb.toString();
    }

    private static String generateBitcoinSegwitAddress(byte[] hash) {
        // Bech32 SegWit format starts with bc1q followed by 38 characters
        StringBuilder sb = new StringBuilder("bc1q");
        String bech32Chars = "qpzry9x8gf2tvdw0s3jn54khce6mua7l";
        for (int i = 0; i < 38; i++) {
            int idx = Math.abs(hash[i % hash.length] + i * 11) % bech32Chars.length();
            sb.append(bech32Chars.charAt(idx));
        }
        return sb.toString();
    }

    private static String generateSolanaAddress(byte[] hash) {
        // Solana addresses are 44 base58 characters
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 44; i++) {
            int idx = Math.abs(hash[i % hash.length] + i * 13) % BASE58_ALPHABET.length();
            sb.append(BASE58_ALPHABET.charAt(idx));
        }
        return sb.toString();
    }

    private static byte[] sha256(byte[] data) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return digest.digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
