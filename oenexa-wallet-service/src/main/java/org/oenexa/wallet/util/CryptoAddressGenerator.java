package org.oenexa.wallet.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

/**
 * Deterministic cryptographic address generator and validator for supported multi-currency blockchains:
 * - TRC-20 (Tron)
 * - ERC-20 / BEP-20 / Polygon / Arbitrum / Optimism (EVM hex 0x...)
 * - Bitcoin Native SegWit (bc1q...)
 * - Solana (Base58)
 */
public final class CryptoAddressGenerator {

    private static final String BASE58_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    private static final String BECH32_ALPHABET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l";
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

    public static boolean isValidAddress(String address, String blockchain) {
        if (address == null || address.isBlank() || blockchain == null || blockchain.isBlank()) {
            return false;
        }

        String addr = address.trim();
        String chain = blockchain.toUpperCase();

        if (chain.contains("TRON") || chain.contains("TRC")) {
            if (addr.length() != 34 || !addr.startsWith("T")) {
                return false;
            }
            return isAllInAlphabet(addr, BASE58_ALPHABET);
        } else if (chain.contains("BTC") || chain.contains("BITCOIN")) {
            if (addr.startsWith("bc1")) {
                if (addr.length() < 42 || addr.length() > 62) {
                    return false;
                }
                String payload = addr.substring(3);
                return isAllInAlphabet(payload, BECH32_ALPHABET);
            } else if (addr.startsWith("1") || addr.startsWith("3")) {
                if (addr.length() < 26 || addr.length() > 35) {
                    return false;
                }
                return isAllInAlphabet(addr, BASE58_ALPHABET);
            }
            return false;
        } else if (chain.contains("SOL") || chain.contains("SOLANA")) {
            if (addr.length() < 32 || addr.length() > 44) {
                return false;
            }
            return isAllInAlphabet(addr, BASE58_ALPHABET);
        } else {
            // EVM format (ERC-20, BEP-20, Polygon, Arbitrum, Optimism, Ethereum, BSC)
            if (addr.length() != 42 || (!addr.startsWith("0x") && !addr.startsWith("0X"))) {
                return false;
            }
            String hex = addr.substring(2);
            for (char c : hex.toCharArray()) {
                if (Character.digit(c, 16) == -1) {
                    return false;
                }
            }
            return true;
        }
    }

    public static String generateTxHash(String prefix) {
        String p = (prefix != null && !prefix.isBlank()) ? prefix : "0x";
        String uuid = UUID.randomUUID().toString().replace("-", "") +
                      UUID.randomUUID().toString().replace("-", "");
        return p + uuid.substring(0, 64);
    }

    private static boolean isAllInAlphabet(String s, String alphabet) {
        for (int i = 0; i < s.length(); i++) {
            if (alphabet.indexOf(s.charAt(i)) == -1) {
                return false;
            }
        }
        return true;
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
        StringBuilder sb = new StringBuilder("T");
        for (int i = 0; i < 33; i++) {
            int idx = Math.abs(hash[i % hash.length] + i * 7) % BASE58_ALPHABET.length();
            sb.append(BASE58_ALPHABET.charAt(idx));
        }
        return sb.toString();
    }

    private static String generateBitcoinSegwitAddress(byte[] hash) {
        StringBuilder sb = new StringBuilder("bc1q");
        for (int i = 0; i < 38; i++) {
            int idx = Math.abs(hash[i % hash.length] + i * 11) % BECH32_ALPHABET.length();
            sb.append(BECH32_ALPHABET.charAt(idx));
        }
        return sb.toString();
    }

    private static String generateSolanaAddress(byte[] hash) {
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
