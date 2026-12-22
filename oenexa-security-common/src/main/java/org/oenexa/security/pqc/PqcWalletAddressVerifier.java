package org.oenexa.security.pqc;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Verifies the non-secret, deterministic address binding used by the ONXC native chain.
 *
 * <p>The node contract is {@code address = SHA3-256(raw ML-DSA-65 public key)}. This class
 * deliberately validates only that binding. It does not parse or cryptographically validate the
 * raw ML-DSA-65 public-key structure, and it does not prove control of the corresponding private
 * key. Callers must require and verify a domain-separated ML-DSA-65 proof of possession before
 * persisting a wallet binding.</p>
 */
public final class PqcWalletAddressVerifier {

    public static final String ML_DSA_65 = "ML-DSA-65";
    public static final String BINDING_VERSION_V1 = "v1";
    public static final int ML_DSA_65_PUBLIC_KEY_BYTES = 1_952;
    public static final int NATIVE_ADDRESS_BYTES = 32;

    private static final String SHA3_256 = "SHA3-256";
    private static final String HEX_PREFIX = "0x";
    private static final Pattern LOWERCASE_HEX = Pattern.compile("[0-9a-f]+");
    private static final HexFormat HEX = HexFormat.of();

    private PqcWalletAddressVerifier() {
    }

    /**
     * Derives the canonical {@code 0x}-prefixed, lower-case ONXC address from a raw ML-DSA-65
     * public key encoded as lower-case hexadecimal, optionally with one {@code 0x} prefix.
     *
     * @param publicKeyHex raw 1,952-byte ML-DSA-65 public key in canonical hexadecimal
     * @return canonical 32-byte ONXC address
     */
    public static String deriveCanonicalAddress(String publicKeyHex) {
        return HEX_PREFIX + HEX.formatHex(digest(decodeRawMlDsa65PublicKey(publicKeyHex), SHA3_256));
    }

    /**
     * Validates the versioned ONXC address derivation contract using constant-time byte comparison.
     *
     * @throws IllegalArgumentException when the algorithm, binding version, public key, or address
     *                                  is unsupported, malformed, or does not match
     */
    public static void verifyAddressBinding(
            String publicKeyHex,
            String address,
            String algorithm,
            String bindingVersion
    ) {
        requireSupportedAlgorithm(algorithm);
        requireSupportedBindingVersion(bindingVersion);

        byte[] publicKey = decodeRawMlDsa65PublicKey(publicKeyHex);
        byte[] claimedAddress = decodeCanonicalAddress(address);
        byte[] derivedAddress = digest(publicKey, SHA3_256);
        if (!MessageDigest.isEqual(derivedAddress, claimedAddress)) {
            throw new IllegalArgumentException("ONXC address does not match the ML-DSA-65 public key");
        }
    }

    /**
     * Returns whether an input matches the supported ONXC raw-key-to-address derivation contract.
     * This is not an ML-DSA key-validity or proof-of-possession check. Cryptographic provider
     * failures are intentionally not converted to {@code false}.
     */
    public static boolean hasMatchingAddressBinding(
            String publicKeyHex,
            String address,
            String algorithm,
            String bindingVersion
    ) {
        try {
            verifyAddressBinding(publicKeyHex, address, algorithm, bindingVersion);
            return true;
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    /**
     * Checks the canonical native-address representation emitted by the ONXC wallet WASM API.
     */
    public static boolean isCanonicalAddress(String address) {
        return address != null
                && address.length() == HEX_PREFIX.length() + (NATIVE_ADDRESS_BYTES * 2)
                && address.startsWith(HEX_PREFIX)
                && LOWERCASE_HEX.matcher(address.substring(HEX_PREFIX.length())).matches();
    }

    static byte[] digest(byte[] input, String algorithm) {
        if (input == null) {
            throw new IllegalArgumentException("Input bytes are required for digest computation");
        }
        try {
            return MessageDigest.getInstance(algorithm).digest(input);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("Required digest algorithm is unavailable: " + algorithm, ex);
        }
    }

    private static byte[] decodeRawMlDsa65PublicKey(String publicKeyHex) {
        if (publicKeyHex == null) {
            throw new IllegalArgumentException("ML-DSA-65 public key is required");
        }
        String encoded = publicKeyHex.startsWith(HEX_PREFIX)
                ? publicKeyHex.substring(HEX_PREFIX.length())
                : publicKeyHex;
        if (encoded.length() != ML_DSA_65_PUBLIC_KEY_BYTES * 2
                || !LOWERCASE_HEX.matcher(encoded).matches()) {
            throw new IllegalArgumentException("ML-DSA-65 public key must be exactly 1,952 lower-case hexadecimal bytes");
        }
        return HEX.parseHex(encoded);
    }

    private static byte[] decodeCanonicalAddress(String address) {
        if (!isCanonicalAddress(address)) {
            throw new IllegalArgumentException("ONXC address must be a canonical lower-case 0x-prefixed 32-byte hexadecimal value");
        }
        return HEX.parseHex(address.substring(HEX_PREFIX.length()));
    }

    private static void requireSupportedAlgorithm(String algorithm) {
        if (!ML_DSA_65.equals(algorithm)) {
            throw new IllegalArgumentException("Unsupported PQC wallet algorithm: " + algorithm);
        }
    }

    private static void requireSupportedBindingVersion(String bindingVersion) {
        if (!BINDING_VERSION_V1.equals(bindingVersion)) {
            throw new IllegalArgumentException("Unsupported PQC wallet binding version: " + bindingVersion);
        }
    }
}
