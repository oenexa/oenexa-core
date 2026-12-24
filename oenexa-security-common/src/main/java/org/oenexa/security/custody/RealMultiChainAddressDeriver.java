package org.oenexa.security.custody;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;

/**
 * Unified real multi-chain cryptographic address deriver for OENEXA Custody (Phase CUSTODY-3):
 * <ul>
 *   <li><b>Ethereum / EVM</b>: EIP-55 checksummed {@code 0x...} from secp256k1 + Keccak-256</li>
 *   <li><b>Bitcoin SegWit v0 (P2WPKH)</b>: BIP-173 Bech32 {@code bc1q...} (mainnet) / {@code tb1q...} (testnet)</li>
 *   <li><b>Tron</b>: Base58Check {@code T...} ({@code 0x41 || last20(Keccak256(uncompressedPubKey))})</li>
 *   <li><b>Solana</b>: Base58-encoded 32-byte RFC 8032 Ed25519 public key derived deterministically from seed</li>
 * </ul>
 */
public final class RealMultiChainAddressDeriver {

    private static final String BECH32_CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l";
    private static final String BASE58_ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz";
    private static final int[] BECH32_GEN = {0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3};

    // RFC 8032 Edwards25519 curve parameters: -x^2 + y^2 = 1 + d*x^2*y^2 (mod p)
    private static final BigInteger ED_P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19));
    private static final BigInteger ED_D = BigInteger.valueOf(-121665)
            .multiply(BigInteger.valueOf(121666).modInverse(ED_P)).mod(ED_P);
    private static final BigInteger ED_BY = BigInteger.valueOf(4)
            .multiply(BigInteger.valueOf(5).modInverse(ED_P)).mod(ED_P);
    private static final BigInteger ED_BX = new BigInteger(
            "15112221349535400772501151409588531511454012693041857206046113283949847762202");

    private record EdPoint(BigInteger x, BigInteger y) {
        static final EdPoint IDENTITY = new EdPoint(BigInteger.ZERO, BigInteger.ONE);
    }

    private RealMultiChainAddressDeriver() {
    }

    /**
     * Derives an EIP-55 checksummed EVM address from a 32-byte secp256k1 private key.
     */
    public static String deriveEvmAddress(byte[] privateKey32) {
        return RealEvmCustodySigner.deriveEvmAddress(privateKey32);
    }

    /**
     * Derives a real Bitcoin SegWit v0 (P2WPKH) Bech32 address ({@code bc1q...} or {@code tb1q...})
     * from a 32-byte secp256k1 private key.
     */
    public static String deriveBitcoinBech32Address(byte[] privateKey32, boolean testnet) {
        byte[] compressedPub = Secp256k1Curve.compressedPublicKey33(new BigInteger(1, validate32(privateKey32)));
        byte[] pubKeyHash20 = hash160(compressedPub);
        return encodeBech32SegWitV0(testnet ? "tb" : "bc", pubKeyHash20);
    }

    /**
     * Derives a real Tron Base58Check address ({@code T...}) from a 32-byte secp256k1 private key.
     */
    public static String deriveTronAddress(byte[] privateKey32) {
        byte[] uncompressed64 = Secp256k1Curve.uncompressedPublicKey64(new BigInteger(1, validate32(privateKey32)));
        byte[] keccak = Keccak256.digest(uncompressed64);
        byte[] payload = new byte[21];
        payload[0] = 0x41; // Tron mainnet/Shasta address prefix
        System.arraycopy(keccak, 12, payload, 1, 20);
        return encodeBase58Check(payload);
    }

    /**
     * Derives a real Solana Base58 address from a 32-byte Ed25519 private seed (RFC 8032).
     */
    public static String deriveSolanaAddress(byte[] ed25519Seed32) {
        byte[] pubKey32 = deriveEd25519PublicKey(validate32(ed25519Seed32));
        return encodeBase58(pubKey32);
    }

    /**
     * Computes the RFC 8032 32-byte Ed25519 public key from a 32-byte seed.
     */
    public static byte[] deriveEd25519PublicKey(byte[] seed32) {
        byte[] digest = sha512(validate32(seed32));
        byte[] clamped = Arrays.copyOfRange(digest, 0, 32);
        clamped[0] &= (byte) 248;
        clamped[31] &= (byte) 127;
        clamped[31] |= (byte) 64;

        BigInteger scalar = fromLittleEndianUnsigned(clamped);
        Arrays.fill(digest, (byte) 0);
        Arrays.fill(clamped, (byte) 0);

        EdPoint pub = edScalarMultiply(new EdPoint(ED_BX, ED_BY), scalar);
        byte[] encoded = toLittleEndian32(pub.y());
        if (pub.x().testBit(0)) {
            encoded[31] |= (byte) 0x80;
        }
        return encoded;
    }

    public static byte[] hash160(byte[] data) {
        return Ripemd160.hash(sha256(data));
    }

    public static byte[] doubleSha256(byte[] data) {
        return sha256(sha256(data));
    }

    public static String encodeBech32SegWitV0(String hrp, byte[] witnessProgram20) {
        if (witnessProgram20 == null || witnessProgram20.length != 20) {
            throw new IllegalArgumentException("P2WPKH witness program must be 20 bytes");
        }
        byte[] fiveBit = convertBits(witnessProgram20, 8, 5, true);
        byte[] data = new byte[1 + fiveBit.length];
        data[0] = 0; // witness version 0
        System.arraycopy(fiveBit, 0, data, 1, fiveBit.length);

        byte[] checksum = createBech32Checksum(hrp, data);
        StringBuilder sb = new StringBuilder(hrp.length() + 1 + data.length + checksum.length);
        sb.append(hrp).append('1');
        for (byte b : data) {
            sb.append(BECH32_CHARSET.charAt(b));
        }
        for (byte b : checksum) {
            sb.append(BECH32_CHARSET.charAt(b));
        }
        return sb.toString();
    }

    public static String encodeBase58Check(byte[] payload) {
        byte[] checksum = doubleSha256(payload);
        byte[] combined = new byte[payload.length + 4];
        System.arraycopy(payload, 0, combined, 0, payload.length);
        System.arraycopy(checksum, 0, combined, payload.length, 4);
        return encodeBase58(combined);
    }

    public static String encodeBase58(byte[] input) {
        int zeros = 0;
        while (zeros < input.length && input[zeros] == 0) {
            zeros++;
        }
        BigInteger value = new BigInteger(1, input);
        StringBuilder sb = new StringBuilder();
        BigInteger base = BigInteger.valueOf(58);
        while (value.signum() > 0) {
            BigInteger[] qr = value.divideAndRemainder(base);
            sb.append(BASE58_ALPHABET.charAt(qr[1].intValue()));
            value = qr[0];
        }
        for (int i = 0; i < zeros; i++) {
            sb.append('1');
        }
        return sb.reverse().toString();
    }

    private static EdPoint edScalarMultiply(EdPoint base, BigInteger scalar) {
        EdPoint result = EdPoint.IDENTITY;
        EdPoint addend = base;
        int bitLen = scalar.bitLength();
        for (int i = 0; i < bitLen; i++) {
            if (scalar.testBit(i)) {
                result = edAdd(result, addend);
            }
            addend = edAdd(addend, addend);
        }
        return result;
    }

    private static EdPoint edAdd(EdPoint p1, EdPoint p2) {
        BigInteger x1y2 = p1.x().multiply(p2.y()).mod(ED_P);
        BigInteger y1x2 = p1.y().multiply(p2.x()).mod(ED_P);
        BigInteger y1y2 = p1.y().multiply(p2.y()).mod(ED_P);
        BigInteger x1x2 = p1.x().multiply(p2.x()).mod(ED_P);
        BigInteger dx1x2y1y2 = ED_D.multiply(x1x2).mod(ED_P).multiply(y1y2).mod(ED_P);

        BigInteger x3 = x1y2.add(y1x2).mod(ED_P)
                .multiply(BigInteger.ONE.add(dx1x2y1y2).mod(ED_P).modInverse(ED_P)).mod(ED_P);
        BigInteger y3 = y1y2.add(x1x2).mod(ED_P)
                .multiply(BigInteger.ONE.subtract(dx1x2y1y2).mod(ED_P).modInverse(ED_P)).mod(ED_P);
        return new EdPoint(x3, y3);
    }

    private static BigInteger fromLittleEndianUnsigned(byte[] le) {
        byte[] be = new byte[le.length];
        for (int i = 0; i < le.length; i++) {
            be[i] = le[le.length - 1 - i];
        }
        return new BigInteger(1, be);
    }

    private static byte[] toLittleEndian32(BigInteger value) {
        byte[] be = value.toByteArray();
        byte[] out = new byte[32];
        int srcPos = Math.max(0, be.length - 32);
        int len = Math.min(32, be.length);
        for (int i = 0; i < len; i++) {
            out[i] = be[srcPos + len - 1 - i];
        }
        return out;
    }

    private static byte[] convertBits(byte[] data, int fromBits, int toBits, boolean pad) {
        int acc = 0;
        int bits = 0;
        int maxv = (1 << toBits) - 1;
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        for (byte value : data) {
            int b = value & 0xFF;
            acc = (acc << fromBits) | b;
            bits += fromBits;
            while (bits >= toBits) {
                bits -= toBits;
                out.write((acc >> bits) & maxv);
            }
        }
        if (pad && bits > 0) {
            out.write((acc << (toBits - bits)) & maxv);
        }
        return out.toByteArray();
    }

    private static byte[] createBech32Checksum(String hrp, byte[] data) {
        byte[] hrpExpanded = hrpExpand(hrp);
        byte[] values = new byte[hrpExpanded.length + data.length + 6];
        System.arraycopy(hrpExpanded, 0, values, 0, hrpExpanded.length);
        System.arraycopy(data, 0, values, hrpExpanded.length, data.length);
        int polymod = bech32Polymod(values) ^ 1;
        byte[] checksum = new byte[6];
        for (int i = 0; i < 6; i++) {
            checksum[i] = (byte) ((polymod >> (5 * (5 - i))) & 31);
        }
        return checksum;
    }

    private static byte[] hrpExpand(String hrp) {
        byte[] hrpBytes = hrp.getBytes(StandardCharsets.US_ASCII);
        byte[] out = new byte[hrpBytes.length * 2 + 1];
        for (int i = 0; i < hrpBytes.length; i++) {
            out[i] = (byte) (hrpBytes[i] >> 5);
            out[i + hrpBytes.length + 1] = (byte) (hrpBytes[i] & 31);
        }
        out[hrpBytes.length] = 0;
        return out;
    }

    private static int bech32Polymod(byte[] values) {
        int chk = 1;
        for (byte v : values) {
            int top = chk >>> 25;
            chk = ((chk & 0x1ffffff) << 5) ^ (v & 0xFF);
            for (int i = 0; i < 5; i++) {
                if (((top >>> i) & 1) != 0) {
                    chk ^= BECH32_GEN[i];
                }
            }
        }
        return chk;
    }

    private static byte[] validate32(byte[] key) {
        if (key == null || key.length != 32) {
            throw new IllegalArgumentException("Key/seed must be exactly 32 bytes");
        }
        return key;
    }

    private static byte[] sha256(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    private static byte[] sha512(byte[] data) {
        try {
            return MessageDigest.getInstance("SHA-512").digest(data);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-512 unavailable", e);
        }
    }
}
