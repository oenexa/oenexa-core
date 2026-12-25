package org.oenexa.security.custody;

import org.oenexa.security.pqc.MlKem768EnvelopeCipher;
import org.oenexa.security.pqc.MlKem768EnvelopeCipher.SealedEnvelope;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.HexFormat;

/**
 * Phase CUSTODY-1: Real BIP-32 / BIP-44 Hierarchical Deterministic (HD) Key Derivation Engine.
 *
 * <p>Implements standard BIP-32 HMAC-SHA512 master key generation ("Bitcoin seed") and
 * hardened child key derivation along SLIP-0044 coin-type paths (BTC=0, ETH/EVM=60, TRX=195, SOL=501),
 * with {@link AutoCloseable} private-key zeroization and post-quantum {@code ML-KEM-768} seed sealing at rest.</p>
 */
public final class Bip32HdKeyEngine {

    public static final int HARDENED_OFFSET = 0x80000000;
    public static final int COIN_TYPE_BITCOIN = 0;
    public static final int COIN_TYPE_ETHEREUM = 60;
    public static final int COIN_TYPE_TRON = 195;
    public static final int COIN_TYPE_SOLANA = 501;

    private static final byte[] BITCOIN_SEED_KEY = "Bitcoin seed".getBytes(StandardCharsets.UTF_8);
    private static final BigInteger SECP256K1_N = new BigInteger(
            "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFEBAAEDCE6AF48A03BBFD25E8CD0364141", 16
    );
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final HexFormat HEX = HexFormat.of();

    private Bip32HdKeyEngine() {
    }

    /**
     * Zeroizable extended private key node (32-byte private key + 32-byte chain code).
     */
    public static final class ExtendedPrivateKey implements AutoCloseable {
        private final byte[] privateKey;
        private final byte[] chainCode;
        private final int depth;
        private final int childIndex;

        public ExtendedPrivateKey(byte[] privateKey, byte[] chainCode, int depth, int childIndex) {
            if (privateKey == null || privateKey.length != 32 || chainCode == null || chainCode.length != 32) {
                throw new IllegalArgumentException("privateKey and chainCode must each be 32 bytes");
            }
            this.privateKey = Arrays.copyOf(privateKey, 32);
            this.chainCode = Arrays.copyOf(chainCode, 32);
            this.depth = depth;
            this.childIndex = childIndex;
        }

        public byte[] privateKeyCopy() {
            return Arrays.copyOf(privateKey, privateKey.length);
        }

        public byte[] chainCodeCopy() {
            return Arrays.copyOf(chainCode, chainCode.length);
        }

        public String privateKeyHex() {
            return HEX.formatHex(privateKey);
        }

        public String chainCodeHex() {
            return HEX.formatHex(chainCode);
        }

        public int depth() {
            return depth;
        }

        public int childIndex() {
            return childIndex;
        }

        @Override
        public void close() {
            Arrays.fill(privateKey, (byte) 0);
            Arrays.fill(chainCode, (byte) 0);
        }
    }

    /**
     * Generates a fresh 64-byte cryptographically secure master seed.
     */
    public static byte[] generateRandomSeed() {
        byte[] seed = new byte[64];
        SECURE_RANDOM.nextBytes(seed);
        return seed;
    }

    /**
     * Seals an HD master seed at rest using post-quantum ML-KEM-768 + AES-256-GCM.
     */
    public static SealedEnvelope sealMasterSeed(PublicKey kemPublicKey, byte[] seed, String vaultContext) {
        if (seed == null || seed.length < 16 || seed.length > 64) {
            throw new IllegalArgumentException("BIP-32 seed must be between 16 and 64 bytes");
        }
        byte[] aad = vaultContext != null ? vaultContext.getBytes(StandardCharsets.UTF_8) : null;
        return MlKem768EnvelopeCipher.seal(kemPublicKey, seed, aad);
    }

    /**
     * Unseals a previously ML-KEM-768-wrapped HD master seed.
     */
    public static byte[] unsealMasterSeed(PrivateKey kemPrivateKey, SealedEnvelope envelope, String vaultContext) {
        byte[] aad = vaultContext != null ? vaultContext.getBytes(StandardCharsets.UTF_8) : null;
        return MlKem768EnvelopeCipher.open(kemPrivateKey, envelope, aad);
    }

    /**
     * Derives the BIP-32 master extended private key (m) from a 16..64-byte seed.
     */
    public static ExtendedPrivateKey deriveMasterKey(byte[] seed) {
        if (seed == null || seed.length < 16 || seed.length > 64) {
            throw new IllegalArgumentException("BIP-32 seed must be between 16 and 64 bytes");
        }
        byte[] i = hmacSha512(BITCOIN_SEED_KEY, seed);
        byte[] il = Arrays.copyOfRange(i, 0, 32);
        byte[] ir = Arrays.copyOfRange(i, 32, 64);
        try {
            validateMasterScalar(new BigInteger(1, il));
            return new ExtendedPrivateKey(il, ir, 0, 0);
        } finally {
            Arrays.fill(i, (byte) 0);
            Arrays.fill(il, (byte) 0);
            Arrays.fill(ir, (byte) 0);
        }
    }

    /**
     * Derives a hardened BIP-32 child key (index >= 0 is automatically OR'd with 0x80000000).
     */
    public static ExtendedPrivateKey deriveHardenedChild(ExtendedPrivateKey parent, int index) {
        if (parent == null) {
            throw new IllegalArgumentException("parent key is required");
        }
        int hardenedIndex = index | HARDENED_OFFSET;
        byte[] data = new byte[1 + 32 + 4];
        byte[] parentPriv = parent.privateKeyCopy();
        byte[] parentChain = parent.chainCodeCopy();
        try {
            data[0] = 0x00;
            System.arraycopy(parentPriv, 0, data, 1, 32);
            ByteBuffer.wrap(data, 33, 4).putInt(hardenedIndex);

            byte[] i = hmacSha512(parentChain, data);
            byte[] il = Arrays.copyOfRange(i, 0, 32);
            byte[] ir = Arrays.copyOfRange(i, 32, 64);
            try {
                BigInteger childInt = deriveChildScalar(new BigInteger(1, il), new BigInteger(1, parentPriv), index);
                byte[] childKeyBytes = to32Bytes(childInt);
                try {
                    return new ExtendedPrivateKey(childKeyBytes, ir, parent.depth() + 1, hardenedIndex);
                } finally {
                    Arrays.fill(childKeyBytes, (byte) 0);
                }
            } finally {
                Arrays.fill(i, (byte) 0);
                Arrays.fill(il, (byte) 0);
                Arrays.fill(ir, (byte) 0);
            }
        } finally {
            Arrays.fill(data, (byte) 0);
            Arrays.fill(parentPriv, (byte) 0);
            Arrays.fill(parentChain, (byte) 0);
        }
    }

    /**
     * Derives a hardened SLIP-0044 / BIP-44 custody key along {@code m/44'/<coinType>'/<account>'/<addressIndex>'}.
     */
    public static ExtendedPrivateKey deriveBip44HardenedKey(byte[] seed, int coinType, int account, int addressIndex) {
        if (coinType < 0 || account < 0 || addressIndex < 0) {
            throw new IllegalArgumentException("coinType, account, and addressIndex must be non-negative");
        }
        try (ExtendedPrivateKey master = deriveMasterKey(seed);
             ExtendedPrivateKey purpose = deriveHardenedChild(master, 44);
             ExtendedPrivateKey coin = deriveHardenedChild(purpose, coinType);
             ExtendedPrivateKey acct = deriveHardenedChild(coin, account)) {
            return deriveHardenedChild(acct, addressIndex);
        }
    }

    static void validateMasterScalar(BigInteger keyInt) {
        if (keyInt.signum() == 0 || keyInt.compareTo(SECP256K1_N) >= 0) {
            throw new IllegalStateException("Derived master key is outside secp256k1 curve order");
        }
    }

    static BigInteger deriveChildScalar(BigInteger ilInt, BigInteger parentInt, int index) {
        BigInteger childInt = ilInt.add(parentInt).mod(SECP256K1_N);
        if (ilInt.compareTo(SECP256K1_N) >= 0 || childInt.signum() == 0) {
            throw new IllegalStateException("Invalid BIP-32 child key derived at index " + index);
        }
        return childInt;
    }

    static byte[] to32Bytes(BigInteger value) {
        byte[] raw = value.toByteArray();
        byte[] out = new byte[32];
        if (raw.length == 32) {
            System.arraycopy(raw, 0, out, 0, 32);
        } else if (raw.length > 32) {
            System.arraycopy(raw, raw.length - 32, out, 0, 32);
        } else {
            System.arraycopy(raw, 0, out, 32 - raw.length, raw.length);
        }
        return out;
    }

    private static byte[] hmacSha512(byte[] key, byte[] data) {
        return hmac("HmacSHA512", key, data);
    }

    static byte[] hmac(String algorithm, byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance(algorithm);
            mac.init(new SecretKeySpec(key, algorithm));
            return mac.doFinal(data);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException(algorithm + " provider unavailable", ex);
        }
    }
}
